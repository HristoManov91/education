package bg.hristomanov.education.sql;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real PG17 cardinality contracts. Oracle counterpart is manual-only. */
@Testcontainers
class PostgresRelationalCardinalityIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Connection open() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    @BeforeAll static void seed() throws SQLException {
        try(var c=open();var s=c.createStatement()) {
            s.execute("""
                CREATE TABLE vm116_rel_parent(tenant_id int NOT NULL,id int NOT NULL,
                    status text NOT NULL, PRIMARY KEY(tenant_id,id))
                """);
            s.execute("INSERT INTO vm116_rel_parent VALUES(10,1,'OPEN'),(10,2,'OPEN'),(20,1,'CLOSED')");
            s.execute("""
                CREATE TABLE vm116_rel_event(event_id int PRIMARY KEY,tenant_id int NOT NULL,
                    id int NOT NULL,status text NOT NULL,day_no int NOT NULL,amount int NOT NULL,
                    FOREIGN KEY(tenant_id,id) REFERENCES vm116_rel_parent(tenant_id,id))
                """);
            s.execute("INSERT INTO vm116_rel_event VALUES(11,10,1,'PAID',1,10),(12,10,1,'PAID',1,10),(21,20,1,'PAID',2,90)");
            s.execute("CREATE TABLE vm116_rel_day(day_no int PRIMARY KEY)");
            s.execute("INSERT INTO vm116_rel_day VALUES(1),(2)");
            s.execute("""
                CREATE TABLE vm116_rel_tag(tenant_id int NOT NULL,id int NOT NULL,tag text NOT NULL,
                    PRIMARY KEY(tenant_id,id,tag),
                    FOREIGN KEY(tenant_id,id) REFERENCES vm116_rel_parent(tenant_id,id))
                """);
            s.execute("INSERT INTO vm116_rel_tag VALUES(10,1,'A'),(10,1,'B'),(10,1,'C')");
            s.execute("CREATE TABLE vm116_rel_a(id int PRIMARY KEY,value int)");
            s.execute("CREATE TABLE vm116_rel_b(id int PRIMARY KEY,value int)");
            s.execute("INSERT INTO vm116_rel_a VALUES(1,10),(2,NULL),(3,30),(4,40)");
            s.execute("INSERT INTO vm116_rel_b VALUES(1,10),(2,NULL),(3,31),(5,50)");
            s.execute("CREATE TABLE vm116_rel_ref(parent_id int,flag text NOT NULL)");
            s.execute("INSERT INTO vm116_rel_ref VALUES(1,'Y'),(NULL,'Y')");
            s.execute("CREATE TABLE vm116_rel_metric(id int PRIMARY KEY,observed_sec int NOT NULL,total int NOT NULL)");
            s.execute("INSERT INTO vm116_rel_metric VALUES(1,0,100),(2,10,120),(3,10,125),(4,20,5),(5,30,35)");
            s.execute("CREATE TABLE vm116_rel_sample(id int PRIMARY KEY)");
            s.execute("INSERT INTO vm116_rel_sample SELECT g FROM generate_series(1,1000) g");
        }
    }

    @Test void crossJoinBuildsCompleteReportGridAndFullCompositeKeyPreventsTenantMixing() throws SQLException {
        try(var c=open()) {
            assertThat(number(c,"SELECT count(*) FROM vm116_rel_parent p CROSS JOIN vm116_rel_day d")).isEqualTo(6);
            assertThat(number(c,"""
                    SELECT count(*) FROM vm116_rel_parent p JOIN vm116_rel_event e ON e.id=p.id
                    WHERE p.tenant_id=10
                    """)).isEqualTo(3); // includes tenant 20 event
            assertThat(number(c,"""
                    SELECT count(*) FROM vm116_rel_parent p JOIN vm116_rel_event e
                    ON e.tenant_id=p.tenant_id AND e.id=p.id WHERE p.tenant_id=10
                    """)).isEqualTo(2);
            assertThat(rows(c,"""
                    SELECT p.tenant_id||':'||p.id||':'||d.day_no||':'||count(e.event_id)
                    FROM vm116_rel_parent p CROSS JOIN vm116_rel_day d
                    LEFT JOIN vm116_rel_event e ON e.tenant_id=p.tenant_id AND e.id=p.id
                        AND e.day_no=d.day_no AND e.status='PAID'
                    GROUP BY p.tenant_id,p.id,d.day_no ORDER BY p.tenant_id,p.id,d.day_no
                    """)).containsExactly("10:1:1:2","10:1:2:0","10:2:1:0","10:2:2:0","20:1:1:0","20:1:2:1");
        }
    }

    @Test void usingJoinsExplicitSharedKeysWhereNaturalJoinSilentlyAddsSameNamedStatus() throws SQLException {
        try(var c=open()) {
            assertThat(rows(c,"""
                    SELECT tenant_id||':'||id||':'||event_id
                    FROM vm116_rel_parent JOIN vm116_rel_event USING(tenant_id,id)
                    ORDER BY tenant_id,id,event_id
                    """)).containsExactly("10:1:11","10:1:12","20:1:21");
            assertThat(number(c,"SELECT count(*) FROM vm116_rel_parent NATURAL JOIN vm116_rel_event")).isZero();
            // The common status name is not part of identity. ON is explicit and permits both projections.
            assertThat(rows(c,"""
                    SELECT p.status||':'||e.status FROM vm116_rel_parent p
                    JOIN vm116_rel_event e ON p.tenant_id=e.tenant_id AND p.id=e.id
                    ORDER BY p.tenant_id,e.event_id
                    """)).containsExactly("OPEN:PAID","OPEN:PAID","CLOSED:PAID");
        }
    }

    @Test void fullOuterJoinReconcilesBothSidesAndDistinguishesMissingRowsFromNullValues() throws SQLException {
        try(var c=open()) {
            assertThat(rows(c,"""
                    SELECT id||':'||CASE WHEN a.id IS NULL THEN 'ONLY_B'
                    WHEN b.id IS NULL THEN 'ONLY_A'
                    WHEN a.value IS NOT DISTINCT FROM b.value THEN 'SAME' ELSE 'DIFFERENT' END
                    FROM vm116_rel_a a FULL OUTER JOIN vm116_rel_b b USING(id)
                    ORDER BY id
                    """)).containsExactly("1:SAME","2:SAME","3:DIFFERENT","4:ONLY_A","5:ONLY_B");
            assertThat(number(c,"""
                    SELECT count(*) FROM vm116_rel_a a FULL JOIN vm116_rel_b b ON a.id=b.id
                    WHERE a.value IS NULL
                    """)).isEqualTo(2); // both an existing null and an absent left row
        }
    }

    @Test void independentToManyJoinsMultiplyAmountsAndPreaggregationRestoresBusinessGrain() throws SQLException {
        try(var c=open()) {
            assertThat(rows(c,"""
                    SELECT count(*)||':'||sum(e.amount)||':'||sum(DISTINCT e.amount)
                    FROM vm116_rel_parent p
                    JOIN vm116_rel_event e ON e.tenant_id=p.tenant_id AND e.id=p.id
                    JOIN vm116_rel_tag t ON t.tenant_id=p.tenant_id AND t.id=p.id
                    WHERE p.tenant_id=10 AND p.id=1
                    """)).containsExactly("6:60:10");
            assertThat(rows(c,"""
                    SELECT p.id||':'||coalesce(e.total,0)||':'||coalesce(t.tags,0)
                    FROM vm116_rel_parent p
                    LEFT JOIN (SELECT tenant_id,id,sum(amount) total FROM vm116_rel_event
                               GROUP BY tenant_id,id) e ON e.tenant_id=p.tenant_id AND e.id=p.id
                    LEFT JOIN (SELECT tenant_id,id,count(*) tags FROM vm116_rel_tag
                               GROUP BY tenant_id,id) t ON t.tenant_id=p.tenant_id AND t.id=p.id
                    WHERE p.tenant_id=10 ORDER BY p.id
                    """)).containsExactly("1:20:3","2:0:0");
        }
    }

    @Test void scalarSubqueryCardinalityAndLateralAggregateHaveDifferentEmptyResultContracts() throws SQLException {
        try(var c=open()) {
            assertThat(rows(c,"SELECT (SELECT amount FROM vm116_rel_event WHERE event_id=99)::text"))
                    .containsExactly((String)null);
            assertThat(number(c,"SELECT (SELECT amount FROM vm116_rel_event WHERE event_id=11)")).isEqualTo(10);
            assertThatThrownBy(() -> rows(c,"SELECT (SELECT amount FROM vm116_rel_event WHERE tenant_id=10 AND id=1)"))
                    .isInstanceOfSatisfying(SQLException.class,e->assertThat(e.getSQLState()).isEqualTo("21000"));
            // Scalar aggregate without GROUP BY always produces one row, even when no events exist.
            assertThat(rows(c,"""
                    SELECT p.id||':'||a.cnt||':'||b.doubled
                    FROM vm116_rel_parent p
                    CROSS JOIN LATERAL (
                        SELECT count(*) cnt, coalesce(sum(e.amount),0) total
                        FROM vm116_rel_event e WHERE e.tenant_id=p.tenant_id AND e.id=p.id
                    ) a CROSS JOIN LATERAL (SELECT a.total*2 doubled) b
                    WHERE p.tenant_id=10 ORDER BY p.id
                    """)).containsExactly("1:2:40","2:0:0");
            assertThat(rows(c,"""
                    SELECT p.id::text FROM vm116_rel_parent p CROSS JOIN LATERAL (
                      SELECT sum(e.amount) total FROM vm116_rel_event e
                      WHERE e.tenant_id=p.tenant_id AND e.id=p.id GROUP BY e.tenant_id,e.id
                    ) a WHERE p.tenant_id=10 ORDER BY p.id
                    """)).containsExactly("1");
        }
    }

    @Test void unqualifiedSubqueryNameCanBindOuterColumnAndNullPoisonsNotIn() throws SQLException {
        try(var c=open()) {
            assertThat(rows(c,"""
                    SELECT p.id::text FROM vm116_rel_parent p WHERE p.tenant_id=10
                    AND p.id IN (SELECT id FROM vm116_rel_ref r WHERE r.flag='Y') ORDER BY p.id
                    """)).containsExactly("1","2"); // inner id actually refers to p.id
            assertThatThrownBy(() -> rows(c,"SELECT r.id FROM vm116_rel_ref r"))
                    .isInstanceOfSatisfying(SQLException.class,e->assertThat(e.getSQLState()).isEqualTo("42703"));
            assertThat(rows(c,"""
                    SELECT p.id::text FROM vm116_rel_parent p WHERE p.tenant_id=10
                    AND p.id IN (SELECT r.parent_id FROM vm116_rel_ref r WHERE r.flag='Y') ORDER BY p.id
                    """)).containsExactly("1");
            assertThat(rows(c,"""
                    SELECT p.id::text FROM vm116_rel_parent p WHERE p.tenant_id=10
                    AND p.id NOT IN (SELECT r.parent_id FROM vm116_rel_ref r WHERE r.flag='Y')
                    """)).isEmpty();
            assertThat(rows(c,"""
                    SELECT p.id::text FROM vm116_rel_parent p WHERE p.tenant_id=10
                    AND NOT EXISTS (SELECT 1 FROM vm116_rel_ref r WHERE r.flag='Y' AND r.parent_id=p.id)
                    """)).containsExactly("2");
        }
    }

    @Test void derivedWindowCalculationHandlesCounterResetAndDuplicateTimeBeforeFiltering() throws SQLException {
        try(var c=open()) {
            assertThat(rows(c,"""
                    SELECT id||':'||coalesce(rate::text,'NA') FROM (
                        SELECT id,CASE WHEN total>=prev_total AND observed_sec>prev_sec
                          THEN (total-prev_total)/(observed_sec-prev_sec) END rate
                        FROM (
                            SELECT id,total,observed_sec,
                                lag(total) OVER(ORDER BY observed_sec,id) prev_total,
                                lag(observed_sec) OVER(ORDER BY observed_sec,id) prev_sec
                            FROM vm116_rel_metric
                        ) w
                    ) rates ORDER BY id
                    """)).containsExactly("1:NA","2:2","3:NA","4:NA","5:3");
            // Filter after calculating LAG, otherwise id 5 loses its predecessor.
            assertThat(number(c,"""
                    SELECT rate FROM (
                      SELECT id,CASE WHEN total>=prev_total AND observed_sec>prev_sec
                        THEN (total-prev_total)/(observed_sec-prev_sec) END rate
                      FROM (SELECT id,total,observed_sec,
                       lag(total) OVER(ORDER BY observed_sec,id) prev_total,
                       lag(observed_sec) OVER(ORDER BY observed_sec,id) prev_sec
                       FROM vm116_rel_metric) w
                    ) rates WHERE id=5
                    """)).isEqualTo(3);
        }
    }

    @Test void randomTopNHasFixedSizeButSamplingIsNotExactCountAndRepeatableSeedIsScoped() throws SQLException {
        try(var c=open()) {
            var random=rows(c,"SELECT id::text FROM vm116_rel_sample ORDER BY random(),id FETCH FIRST 7 ROWS ONLY");
            assertThat(random).hasSize(7).doesNotHaveDuplicates().allMatch(id->Integer.parseInt(id)>=1&&Integer.parseInt(id)<=1000);
            String sample="SELECT id::text FROM vm116_rel_sample TABLESAMPLE BERNOULLI(10) REPEATABLE(42) ORDER BY id";
            var first=rows(c,sample);
            assertThat(rows(c,sample)).isEqualTo(first);
            assertThat(first).doesNotHaveDuplicates().allMatch(id->Integer.parseInt(id)>=1&&Integer.parseInt(id)<=1000);
            // Boundaries are deterministic; no flaky claim that a 10% sample must have a certain count.
            assertThat(number(c,"SELECT count(*) FROM vm116_rel_sample TABLESAMPLE BERNOULLI(0)")).isZero();
            assertThat(number(c,"SELECT count(*) FROM vm116_rel_sample TABLESAMPLE BERNOULLI(100)")).isEqualTo(1000);
        }
    }

    private static List<String> rows(Connection c,String sql) throws SQLException {
        try(var s=c.createStatement();var r=s.executeQuery(sql)) {
            var out=new ArrayList<String>();while(r.next())out.add(r.getString(1));return out;
        }
    }
    private static long number(Connection c,String sql) throws SQLException {
        var result=rows(c,sql);assertThat(result).hasSize(1);return Long.parseLong(result.getFirst());
    }
}
