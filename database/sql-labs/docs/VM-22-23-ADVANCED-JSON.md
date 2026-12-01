# VM-22/23/04 — Advanced JSON and relational integration (PostgreSQL 17 / Oracle 19c)

> Разширение на [VM-22 basic mapping](../../../persistence/hibernate-performance/docs/VM-22-ADVANCED-TYPES.md), [VM-23 native SQL](VM-23-NATIVE-SQL-PROCEDURES.md) и [VM-04 indexes](VM-04-INDEXES-AND-PLANS.md). Не е нов VM модул. [7 PG17 JDBC integration tests](../src/test/java/bg/hristomanov/education/sql/PostgresJsonRelationalIT.java) и [3 Hibernate PG17 tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresJsonMappingIT.java). Oracle 19c: [manual SQL](../sql/oracle/vm116-advanced-json.sql), не е изпълнен срещу Oracle. [Database index](../../README.md).

## 1. Production case — JSON as an extension, not a second database

При протокол за проверка имаме стабилни id, tenant, status, дата и FK към проверяващ. Различните източници подават допълнителни атрибути: channel, risk, списък с измервания. Audit history пази before/after snapshot. Схемата на metadata се променя. Екипът предлага всичко да бъде един JSON документ, после прави LIKE върху текста, пропуска грешни типове и записва целия стар документ при concurrent update.

~~~mermaid
flowchart LR
  A["Validated command / typed DTO"] --> B["Relational columns: identity, tenant, status, FK, version"]
  A --> C["Versioned JSON: bounded extensible metadata"]
  B --> D["Constraints and transactions"]
  C --> D
  D --> E["Typed JSON extraction / indexes"]
  E --> F["Relational report / projection"]
~~~

JSON е подходящ за bounded, aggregate-owned, optional metadata, payload/snapshot или събития с явен schemaVersion. Не е оправдание за липса на model. Полета, участващи в authorization, business identity, FK, uniqueness, frequent joins or independent updates, често са по-добри като typed columns/child tables. Денормализиран snapshot може умишлено да запази историческа стойност; не го използвай като актуален source of truth за entity. Печелим flexibility и локалност; плащаме за validation, schema migration, serialization, write/lock amplification и DB-specific query semantics.

## 2. Storage and version boundaries

| Concern | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Validated document type | json and jsonb | VARCHAR2 / CLOB / BLOB plus IS JSON check |
| Text fidelity | json preserves input text; jsonb normalizes whitespace/key order, keeps last duplicate key | textual storage can preserve supplied text, subject to encoding/LOB handling; JSON functions may reserialize |
| Binary representation | jsonb decomposed representation, supports GIN | native JSON data type starts in 21c; 19c OSON BLOB is documented for Autonomous Database only |
| Duplicate keys | json accepts duplicates, jsonb collapses them | default allows duplicates, member chosen by query evaluation is unspecified; WITH UNIQUE KEYS rejects |
| SQL/JSON query | JSON_VALUE/QUERY/EXISTS/TABLE in PG17, plus operators/functions | JSON_VALUE/QUERY/EXISTS/TABLE and dot notation |
| SQL BOOLEAN | native boolean | 19c SQL has no BOOLEAN; JSON boolean can be projected as VARCHAR2 'true'/'false' |
| Empty SQL string | distinct from NULL | VARCHAR2 empty string becomes SQL NULL |
| Typed scalar index | expression B-tree and GIN operator classes | JSON_VALUE function-based / virtual column index; JSON search index (Oracle Text) |

Use jsonb for frequently queried PG metadata unless exact input text is required. Neither jsonb nor an ORM reserialization promises byte-for-byte evidence preservation. Store signed raw bytes separately if that is a requirement. PG validates JSON grammar at input; use text IS JSON OBJECT WITH UNIQUE KEYS before conversion if duplicate rejection matters, because JSONB has already discarded duplicate members. Reject duplicates at trusted ingestion and across all writers. Oracle default IS JSON syntax is lax; use IS JSON (STRICT) WITH UNIQUE KEYS for a strict textual column and NOT NULL if SQL NULL is forbidden. Size the column: VARCHAR2 has byte/character and MAX_STRING_SIZE limits; LOB needs appropriate encoding, JDBC API, length limits and lifecycle. Oracle BLOB textual JSON uses UTF-8; measure size and workload, do not claim a universal CLOB/BLOB speed factor.

~~~sql
-- PG17
CREATE TABLE pg_document(id bigint PRIMARY KEY,payload jsonb NOT NULL);
-- Oracle19c (textual JSON, not Oracle21c native JSON)
CREATE TABLE ora_document(id NUMBER(19,0) PRIMARY KEY,
  payload CLOB NOT NULL CHECK (payload IS JSON (STRICT) WITH UNIQUE KEYS));
~~~

## 3. Missing, null, empty string, type error: different states

Example object {"flag":null,"label":"","risk":7,"items":[{"code":"A","qty":2}]}.

| Case | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| SQL NULL column | payload IS NULL | payload IS NULL |
| Explicit JSON null at flag | payload->'flag' = 'null'::jsonb; key exists | JSON_EXISTS(payload,'$.flag') true, JSON_VALUE returns SQL NULL |
| Missing flag | payload->'flag' IS NULL (for non-null object); key absent | JSON_EXISTS false, JSON_VALUE SQL NULL by default |
| Empty JSON string | ->> returns empty string | JSON_VALUE returning VARCHAR2 collapses empty string to SQL NULL |
| Wrong shape/object passed to scalar extraction | JSON_VALUE ON ERROR policy | JSON_VALUE ON ERROR policy |
| JSON fragment | ->, #>, JSON_QUERY (PG17) | JSON_QUERY with explicit wrapper/RETURNING CLOB as appropriate |

Do not infer missing vs explicit null from ->> or JSON_VALUE alone. Check document existence and path presence separately; distinguish JSON types where required. Oracle empty-string case requires an explicit representation/policy; existence alone cannot distinguish present null from present empty string using only the scalar VARCHAR2 result. JSON_QUERY with wrapper can preserve JSON structure. PG jsonb_typeof(payload->'flag') returns 'null' for JSON null and SQL NULL for absent. The PG question-mark key-exists operator is top-level; in pgJDBC prepared SQL use the driver-specific escaped operator ?? or a fixed SQL expression/function, not a second unbound placeholder. Test actual query/index eligibility when substituting a function.

~~~sql
-- PostgreSQL17
SELECT payload->>'channel', payload#>'{meta,risk}',
       JSON_VALUE(payload,'$.risk' RETURNING integer NULL ON EMPTY ERROR ON ERROR)
FROM pg_document;
-- Oracle19c
SELECT JSON_VALUE(payload,'$.channel' RETURNING VARCHAR2(32) ERROR ON ERROR NULL ON EMPTY),
       JSON_VALUE(payload,'$.risk' RETURNING NUMBER ERROR ON ERROR NULL ON EMPTY)
FROM ora_document;
~~~

Both support SQL/JSON scalar/query/existence functions, but syntax order and supported return types differ. PG17 JSON_QUERY can return JSON null directly; Oracle19c JSON_QUERY is commonly used for objects/arrays and may require a wrapper for scalars. PG casts context to jsonb before SQL/JSON functions, and malformed conversion can fail before ON ERROR handling. Oracle defaults NULL ON ERROR for JSON_VALUE; be explicit when missing is legitimate but invalid shape/type must fail. Conversion to NUMBER/integer can accept numeric strings; it is not proof of actual JSON number type. Lax path evaluation can auto-wrap/unwrap arrays; use explicit path and test expected shapes. Bind values, use fixed reviewed paths and PASSING variables where appropriate; avoid building path expressions from untrusted input. Never trust a client-supplied tenant field in JSON as authorization.

## 4. JSON_TABLE and relational joins

PG17 supports SQL/JSON JSON_TABLE (do not repeat older claim it is Oracle/MySQL-only). Earlier PG releases often use jsonb_array_elements/jsonb_to_recordset with lateral joins. For this fixture both DBs can use:

~~~sql
SELECT d.id,j.ord,j.code,j.qty
FROM vm116_json_doc d
CROSS JOIN JSON_TABLE(d.payload,'$.items[*]' COLUMNS (
  ord FOR ORDINALITY,
  code VARCHAR(20) PATH '$.code',
  qty INTEGER PATH '$.qty'
)) j
WHERE d.id=1
ORDER BY d.id,j.ord;
~~~

Use VARCHAR2 and NUMBER types in Oracle-specific SQL. FOR ORDINALITY is 1-based; JSON array indexes are 0-based. Cross join drops a parent with zero matched elements; left join lateral (PG) or LEFT JOIN JSON_TABLE ... ON 1=1 (Oracle) retains parent. Use COUNT(j.ord), not COUNT(*) to count real elements after a left join. Two independent array expansions can multiply rows; sibling NESTED clauses in SQL/JSON have union semantics, not an arbitrary Cartesian product. Join/aggregate separately where needed. JSON_TABLE produces virtual relational rows, not durable child identities or foreign keys. For frequently edited children, FK checks and uniqueness, normal child table is simpler. Use explicit error/empty handling for bad column values; avoid default NULL silently masking data corruption. The test compares JSON_TABLE to jsonb_array_elements WITH ORDINALITY, checks exact rows and empty parent.

## 5. Index the query, not "JSON in general"

~~~sql
-- PG17
CREATE INDEX doc_channel_ix ON pg_document ((payload->>'channel'));
CREATE INDEX doc_gin_ix ON pg_document USING gin(payload jsonb_ops);
-- Alternative, not blindly another index on every table:
CREATE INDEX doc_gin_path_ix ON pg_document USING gin(payload jsonb_path_ops);

-- Oracle19c scalar path with explicit return type/error policy
CREATE INDEX ora_risk_ix ON ora_document
  (JSON_VALUE(payload,'$.risk' RETURNING NUMBER ERROR ON ERROR NULL ON EMPTY));
~~~

PG jsonb_ops supports key existence, containment and jsonpath indexable predicates; jsonb_path_ops supports containment and certain jsonpath predicates but not key existence, and empty structures have no path_ops entries. Choose by actual query shapes and size/write cost. An expression B-tree is useful for equality/range/order on one typed scalar; text ordering '100' vs '9' is not numeric ordering. Use a typed extraction/cast with validated data. Oracle query expression, path and RETURNING type must match function-based index eligibility. ERROR ON ERROR can reject bad data at index creation or writes; NULL ON EMPTY allows missing optional field. B-tree does not store fully null keys, so index alone does not enforce required property. Virtual typed columns can be indexed and combined with tenant/status; Oracle JSON search index is Oracle Text, with different synchronization, privileges, edition/licensing/operational considerations from PG GIN. No blanket recommendation or runtime proof of JSON search index.

The PG test creates small selective fixtures and checks actual EXPLAIN output for candidate index names under **scoped enable_seqscan=off** to demonstrate eligibility, not normal planner choice or a benchmark. It asserts exact counts and uses separate ops/path_ops tables. In real work measure actual execution plans, rows, buffers, index size, write amplification, selectivity and latency before/after. JSON writes can change the indexed document and inhibit HOT updates; large values may be TOASTed in PG, Oracle LOB storage has separate rules. Neither partial JSON SQL update nor @DynamicUpdate guarantees in-place physical update or lower redo/WAL.

## 6. Constraints and schema evolution

JSON validity is not business validity. SQL CHECK accepts UNKNOWN. PG example CHECK(jsonb_typeof(payload->'risk')='number') lets missing keys through. Instead enforce required type with IS TRUE, and guard casts (CASE) to avoid evaluation-order assumptions; test missing, null, wrong type and out-of-range values. For Oracle use strict JSON validity plus typed virtual column with explicit extraction policy and CHECK(risk_num IS NOT NULL AND risk_num BETWEEN 0 AND 100), or put required risk in a normal NUMBER column. Typed extraction may accept numeric strings; validate exact JSON type at ingestion or use approved SQL/JSON type predicates before claiming equivalence. Cross-row uniqueness/FK/independent children are better modeled relationally.

Versioned JSON is still a schema. Use expand/read-both, write-new, bounded idempotent backfill, validate, contract only after old writers retire. Example v1 uses source; v2 uses channel. Read CASE on schemaVersion (do not silently COALESCE explicit null with missing). Backfill only recognized version with expected field type, preserve unknown extension fields, bump version atomically when applicable. Reject or quarantine unsupported schema versions; avoid deserialize/reserialize with a typed DTO that drops unknown fields during unrelated changes. Validate document size and arrays, sensitive data retention, audit/access and schema evolution. Use [Flyway](VM-25-FLYWAY-MIGRATIONS.md) for controlled changes; Oracle DDL commits implicitly unlike much PG DDL. SQL fixture demonstrates two runs of backfill (second updates zero), preservation of extension and v2 value.

## 7. Updating JSON without lost updates

A and B read {"a":1,"b":1}. A writes a=2; B replaces document from stale snapshot with b=2 and a=1. Both commits succeed; A's update is lost. Updating different JSON keys is not independently locked: they share one row. Use a numeric @Version / CAS and check row count, or explicit database-relative patch when business semantics allow reapplying it to the latest row. For cross-field invariants validate atomically, don't blindly merge.

~~~sql
-- PG17: set explicit JSON null or delete are DIFFERENT operations
UPDATE pg_document SET payload=jsonb_set(payload,'{flag}','null'::jsonb,true)
WHERE id=1;
UPDATE pg_document SET payload=payload-'flag' WHERE id=1;

-- Oracle19c: JSON Merge Patch uses null to DELETE a member, not store JSON null
UPDATE ora_document SET payload=JSON_MERGEPATCH(payload,'{"flag":null}' RETURNING CLOB ERROR ON ERROR)
WHERE id=1;
~~~

PG jsonb_set requires existing intermediate path for nested insertion; create_if_missing applies to final step. jsonb_set_lax handles SQL NULL with explicit treatment. JSONB || is shallow concatenation, not RFC7396 recursive merge patch. Oracle19c JSON_MERGEPATCH recursively merges objects, replaces whole arrays, removes null-valued patch members; cannot set explicit JSON null or patch an individual array element. Some 19c updates expose JSON_TRANSFORM; verify exact RU/availability, not assumed baseline. Explicit null requires different reviewed transformation or validated full replacement with CAS. Always bound/serialize patch data, not concatenated SQL. Tests demonstrate stale full replacement losing key, sequential committed DB-relative updates preserving distinct keys, and stale version rejection. No guarantee that concurrent conflicting writes to same key should both succeed. Oracle manual uses MERGEPATCH/CAS; no Oracle concurrency runtime claim. See [transactions](../../transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md).

## 8. Hibernate mapping and resource boundaries

Use current Hibernate 7.4 built-in @JdbcTypeCode(SqlTypes.JSON), not obsolete @TypeDef. Existing Map fixture remains in VM-22. Additional PG17 lab maps immutable record value with nested record list, version and @DynamicUpdate. Record gives value equality; copy nested list to avoid shallow mutability. Replace whole value explicitly; no generic guarantee of in-place mutation detection for every Java type/mapper. String, JsonNode and custom POJO have distinct serialization and equality contracts; record/list fixture proves only its own mapping. Hibernate JSON mapper is autodetected or configured with hibernate.type.json_format_mapper; actual project uses existing Jackson 3 dependency. Avoid permissive polymorphic deserialization of untrusted data; validate type discriminators and schema. PostgreSQL jsonb type is checked with pg_typeof, not a string contains assertion. JDBC native SQL can use CAST(? AS jsonb) for serialized validated text; don't bind arbitrary byte[] and assume JSONB. Oracle19c mapping needs actual dialect/driver and DDL: VARCHAR2/CLOB/BLOB storage plus IS JSON; Hibernate JSON type chooses dialect-specific JDBC mapping, columnDefinition alone doesn't prove binding. Use explicit CLOB string/character-stream adapter or verified JSON mapping; test size, encoding, null, round-trip and LOB ownership on Oracle, no Oracle Hibernate runtime or Hypersistence Utils dependency here.

@DynamicUpdate avoids sending unchanged large JSON attribute when only scalar column changes; increases SQL shape variation, may reduce statement reuse/batching. It is not a JSON patch engine or a replacement for @Version. Actual tests inspect UPDATE SQL with/without changed payload and reload persisted value. Native JSON updates bypass managed state, callbacks/Envers and L2 assumptions; flush before opaque SQL where needed, refresh/clear after, maintain version and audit/invalidation policy. Existing VM-23 procedure sync and VM-27 audit lessons cover this. Prefer DTO projection for reports over loading full large managed JSON entities.

## 9. Decision contract and evidence

| Technique | When / benefit | When not / cost / alternative | Evidence |
| --- | --- | --- | --- |
| JSON document | bounded extensible metadata or historical snapshot | relational identity, FK, independently edited children; use typed columns/tables | text/binary + required constraints tests |
| JSON_VALUE / JSON_TABLE | typed filtering or reporting over arrays | default null can hide invalid input, array multiplication; normalize if frequent | PG scalar/null/table contracts + Oracle manual |
| Expression / GIN / function-based index | measured selective query | one-shot, expensive write-heavy documents, wrong operator/type; measure | controlled PG index eligibility and Oracle manual |
| Versioned backfill | schema evolves across deployments | unbounded rewrite, dropped unknown keys; expand/contract | PG idempotent migration, Oracle example |
| DB-relative patch / CAS | stale aggregate update risk | conflicting business keys/invariants; version and explicit merge policy | PG negative/positive controls, manual Oracle |
| Record + @DynamicUpdate | typed bounded value and large infrequently changed payload | changing schema unknown fields, many SQL shapes; Map or relational | actual PG Hibernate contracts |

[Exercises](../EXERCISES-ADVANCED-JSON.md) · [NotebookLM](../NOTEBOOKLM-ADVANCED-JSON.md). Run from root: mvn -pl database/sql-labs,persistence/hibernate-performance -Ppostgres-integration verify (Docker). No performance numbers, Oracle runtime evidence, MySQL or SQL Server execution claimed.

## Original sources and official contracts

- Vlad: [PG property extraction (2020-12-22)](https://vladmihalcea.com/json-property-value-postgresql/), [MySQL JSON_TABLE (2020-10-21)](https://vladmihalcea.com/mysql-json-table/), [SQL Server OPENJSON (2021-02-18)](https://vladmihalcea.com/sql-server-openjson/), [MySQL JSON index (2021-04-29)](https://vladmihalcea.com/index-json-columns-mysql/). Shared concepts adapted, vendor-specific implementations not run.
- Vlad: [String JSON (2019-02-06)](https://vladmihalcea.com/map-string-jpa-property-json-column-hibernate/), [JsonNode/EAV (2017-08-08)](https://vladmihalcea.com/how-to-store-schema-less-eav-entity-attribute-value-data-using-json-and-hibernate/), [records (2020-11-18)](https://vladmihalcea.com/java-records-json-hibernate/), [Oracle JSON (2019-09-17, updated to mention 21c)](https://vladmihalcea.com/oracle-json-jpa-hibernate/), [DynamicUpdate](https://vladmihalcea.com/hibernate-dynamic-update-json-properties/). Selected sections inspected; older Hypersistence examples adapted to built-in Hibernate JSON mapping. [Collections](https://vladmihalcea.com/how-to-map-json-collections-using-jpa-and-hibernate/) and [Map](https://vladmihalcea.com/java-map-json-jpa-hibernate/) follow-up articles were later reviewed in #158 and linked to existing tests.
- [PG17 JSON types/indexes](https://www.postgresql.org/docs/17/datatype-json.html), [JSON functions/JSON_TABLE](https://www.postgresql.org/docs/17/functions-json.html).
- [Oracle19c JSON storage](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/overview-of-storage-and-management-of-JSON-data.html), [strict/unique keys](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/conditions-is-json-and-is-not-json.html), [JSON_VALUE](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/function-JSON_VALUE.html), [JSON_QUERY](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/function-JSON_QUERY.html), [JSON_EXISTS](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/condition-JSON_EXISTS.html), [JSON_TABLE](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/function-JSON_TABLE.html), [indexes](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/indexes-for-json-data.html), [JSON_MERGEPATCH](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/updating-json-document-json-merge-patch.html).
- [Hibernate 7.4 user guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/) (JSON mapping and dynamic update; pinned project version is separately tested by CI).

For current [VM-22/17 specialized mapping and version notes](../../../persistence/hibernate-performance/docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md#8-specialized-types--само-липсващите-contracts-ag1b3), see allowlisted polymorphic JSON, persistence mapper isolation, encrypted JSON boundaries, native named enum and SQL array shape. Do not duplicate the JSON schema/patch/index labs here.
