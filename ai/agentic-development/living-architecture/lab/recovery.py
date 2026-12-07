"""Disposable PostgreSQL lab: bounded local HTTP incident and data-safe recovery."""
import argparse
import json
from http.server import BaseHTTPRequestHandler, HTTPServer
import os
from pathlib import Path
import threading
from urllib.error import HTTPError
from urllib.request import urlopen

import psycopg
from psycopg import errors

BUDGET = 1000
DB = "dsf_lab"
ADMIN = "dsf_admin"
OBSERVER = "dsf_observer"
EXISTS = """SELECT o.id FROM dsf.orders o
WHERE EXISTS (SELECT 1 FROM dsf.membership m WHERE m.group_id=%s AND m.order_id=o.id)
ORDER BY o.id"""
DISTINCT_JOIN = """SELECT o.id FROM dsf.orders o
JOIN (SELECT DISTINCT order_id FROM dsf.membership WHERE group_id=%s) m ON m.order_id=o.id
ORDER BY o.id"""
RAW_JOIN = """SELECT o.id FROM dsf.orders o
JOIN dsf.membership m ON m.order_id=o.id WHERE m.group_id=%s ORDER BY o.id"""


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def connect(user, password):
    # Explicit fixture identity; never read arbitrary DSN or production connection config.
    return psycopg.connect(host="127.0.0.1", port=int(os.environ.get("PGPORT", "55432")),
                           dbname=DB, user=user, password=password, connect_timeout=5,
                           options="-c statement_timeout=15000 -c search_path=pg_catalog")


def init():
    with connect(ADMIN, "dsf_admin_local") as conn:
        with conn.cursor() as c:
            c.execute("SELECT current_database(), current_user, current_setting('server_version')")
            db, user, version = c.fetchone()
            require((db, user) == (DB, ADMIN), "not lab identity")
            c.execute("SELECT to_regnamespace('dsf'), EXISTS (SELECT 1 FROM pg_roles WHERE rolname='dsf_observer')")
            require(c.fetchone() == (None, False), "already initialized: use a fresh disposable service")
            c.execute("CREATE SCHEMA dsf")
            c.execute("CREATE TABLE dsf.orders (id integer PRIMARY KEY)")
            c.execute("CREATE TABLE dsf.membership (group_id integer NOT NULL, order_id integer)")
            c.execute("INSERT INTO dsf.orders SELECT i FROM generate_series(1,6000) AS g(i)")
            # Each group has N unique non-null IDs. Add duplicate and NULL for nonempty groups.
            for group, n in enumerate((0, 10, 1000, 1001, 5000)):
                c.execute("INSERT INTO dsf.membership SELECT %s,i FROM generate_series(1,%s) AS g(i)", (group, n))
                if n:
                    c.execute("INSERT INTO dsf.membership VALUES (%s,1),(%s,NULL)", (group, group))
            c.execute("CREATE INDEX ON dsf.membership (group_id,order_id)")
            c.execute("ANALYZE dsf.orders")
            c.execute("ANALYZE dsf.membership")
            c.execute("CREATE ROLE dsf_observer LOGIN PASSWORD 'dsf_observer_local' NOSUPERUSER NOCREATEDB NOCREATEROLE")
            c.execute("GRANT CONNECT ON DATABASE dsf_lab TO dsf_observer")
            c.execute("GRANT USAGE ON SCHEMA dsf TO dsf_observer")
            c.execute("GRANT SELECT ON ALL TABLES IN SCHEMA dsf TO dsf_observer")
            return version


def observer():
    return connect(OBSERVER, "dsf_observer_local")


def ids(c, group):
    # The old implementation deduplicates selected IDs in application memory.
    c.execute("SELECT DISTINCT order_id FROM dsf.membership WHERE group_id=%s AND order_id IS NOT NULL ORDER BY order_id", (group,))
    return [r[0] for r in c.fetchall()]


def query_in(values):
    if not values:
        return "SELECT id FROM dsf.orders WHERE false ORDER BY id", ()
    return "SELECT id FROM dsf.orders WHERE id IN (" + ",".join(["%s"] * len(values)) + ") ORDER BY id", tuple(values)


def result(c, sql, params):
    c.execute(sql, params)
    return [r[0] for r in c.fetchall()]


def counts(c):
    c.execute("SELECT (SELECT count(*) FROM dsf.orders), (SELECT count(*) FROM dsf.membership)")
    return list(c.fetchone())


def compare_queries():
    evidence = []
    with observer() as conn:
        with conn.cursor() as c:
            c.execute("SELECT current_user")
            require(c.fetchone()[0] == OBSERVER, "wrong observer identity")
            before = counts(c)
            for group, n in enumerate((0, 10, 1000, 1001, 5000)):
                v = ids(c, group)
                query, params = query_in(v)
                in_result = result(c, query, params)
                exists_result = result(c, EXISTS, (group,))
                distinct_result = result(c, DISTINCT_JOIN, (group,))
                raw = result(c, RAW_JOIN, (group,))
                require(in_result == exists_result == distinct_result == list(range(1, n + 1)),
                        f"membership equality failed: {n}")
                require(len(raw) == n + (1 if n else 0), "raw join multiplicity")
                evidence.append({"members": n, "bound_parameters": len(params), "result_rows": len(in_result),
                                 "raw_join_rows": len(raw), "equal_exact_sorted_ids": True})
            v = ids(c, 4)
            q, params = query_in(v)
            c.execute("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) " + q, params)
            list_plan = c.fetchone()[0]
            c.execute("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) " + EXISTS, (4,))
            exists_plan = c.fetchone()[0]
    # A separate transaction deliberately attempts a denied write as the real restricted login.
    denied = None
    try:
        with observer() as conn:
            conn.execute("DELETE FROM dsf.orders WHERE id=1")
            # If unexpectedly permitted, roll back rather than commit.
            conn.rollback()
    except errors.InsufficientPrivilege as exc:
        denied = exc.sqlstate
    require(denied == "42501", "observer mutation must be denied")
    return before, evidence, list_plan, exists_plan, denied


def run_http():
    logs = []
    paths = {"/old-small": ("old", 1), "/old-large": ("old", 3), "/fixed-large": ("fixed", 3)}

    class Handler(BaseHTTPRequestHandler):
        def log_message(self, *_):
            pass

        def do_GET(self):
            if self.path not in paths:
                self.send_error(404)
                return
            mode, group = paths[self.path]
            request_id = "dsf-" + self.path[1:]
            with observer() as conn, conn.cursor() as c:
                if mode == "old":
                    values = ids(c, group)
                    if len(values) > BUDGET:
                        status, data = 500, {"error": "BIND_BUDGET", "request_id": request_id}
                        logs.append({"request_id": request_id, "status": status, "diagnostic": "BIND_BUDGET",
                                     "observed_bind_count": len(values), "budget": BUDGET})
                    else:
                        q, params = query_in(values)
                        status, data = 200, {"ids": result(c, q, params)}
                else:
                    status, data = 200, {"ids": result(c, EXISTS, (group,))}
            if status == 200:
                logs.append({"request_id": request_id, "status": status, "result_count": len(data["ids"])})
            body = json.dumps(data).encode()
            self.send_response(status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.send_header("X-Request-ID", request_id)
            self.end_headers()
            self.wfile.write(body)

    server = HTTPServer(("127.0.0.1", 0), Handler)
    worker = threading.Thread(target=server.serve_forever, daemon=True)
    worker.start()
    try:
        actual = []
        for path, expected_status, n in (("/old-small", 200, 10), ("/old-large", 500, None), ("/fixed-large", 200, 1001)):
            try:
                response = urlopen(f"http://127.0.0.1:{server.server_port}{path}", timeout=20)
            except HTTPError as exc:
                response = exc
            with response:
                payload = json.load(response)
                require(response.status == expected_status, "unexpected HTTP status: " + path)
                require(response.headers["X-Request-ID"] == "dsf-" + path[1:], "request ID mismatch")
                if n is not None:
                    require(payload["ids"] == list(range(1, n + 1)), "unexpected HTTP membership")
                else:
                    require(payload["error"] == "BIND_BUDGET", "unexpected error")
                actual.append({"path": path, "status": response.status})
        require(any(row.get("observed_bind_count") == 1001 and row.get("status") == 500 for row in logs),
                "missing incident diagnostic")
        return actual, logs
    finally:
        server.shutdown()
        worker.join(timeout=5)
        server.server_close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    version = init()
    before, cases, list_plan, exists_plan, denied = compare_queries()
    http, logs = run_http()
    with observer() as conn, conn.cursor() as c:
        after = counts(c)
        require(before == after, "recovery changed stored data counts")
        require(result(c, EXISTS, (3,)) == list(range(1, 1002)), "membership changed")
    report = {"server_version": version, "application_budget": BUDGET, "queries": cases,
              "observer_delete_sqlstate": denied, "http": http, "counts_before": before,
              "counts_after": after, "logs": logs}
    for name, data in (("report", report), ("in-plan", list_plan), ("exists-plan", exists_plan)):
        (args.out / (name + ".json")).write_text(json.dumps(data, indent=2))
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
