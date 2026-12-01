# VM-04 · PostgreSQL access methods, advanced indexes и HOT (P1)

## Production case
Каталог с JSON metadata, диапазони, timestamps и често обновяван status. Екип добавя B-tree на всяка колона. Writes стават тежки, query с JSON containment не използва подходящ access path, а huge append-only history има прекалено голям индекс. Index access method, operator class и query shape трябва да съвпадат. Не добавяме индекс без measured workload.

## Избор на access method
| Тип | Кога / проблем | Кога НЕ | Печалба | Цена / алтернатива |
| --- | --- | --- | --- | --- |
| B-tree | equality, range, sorting, uniqueness | containment на arbitrary JSON | универсален и подреден | disk/write cost; GIN за containment |
| Hash | equality-only | range, sorting, unique constraint | специализиран lookup | тесен набор операции; B-tree default |
| GIN | inverted index за jsonb containment, arrays, full text (operator class) | write-heavy със слаб read benefit | намира многозначни компоненти | write/pending-list/size overhead; normalized columns |
| GiST | ranges, overlap, spatial/nearest-neighbor при правилен opclass | прост equality workload | extensible search | opclass-dependent behavior/recheck; B-tree |
| SP-GiST | partitioned search space, напр. point opclasses | без compatible operator | специализирана геометрия/структури | trade-offs по data distribution; GiST |
| BRIN | huge physically correlated table, time range | силно разбъркани heap values | малък summary index | lossy candidates/recheck; B-tree |

```sql
CREATE INDEX adv_gin ON catalog USING gin(attributes);
CREATE INDEX adv_gist ON catalog USING gist(validity);
CREATE INDEX adv_brin ON catalog USING brin(created_on);
SELECT id FROM catalog WHERE attributes @> '{"risk":"HIGH"}'::jsonb;
```

Избирай и operator class: jsonb_ops vs jsonb_path_ops (различно покритие на операторите; не универсален „по-бърз“ избор). Измери size/write impact, buffers, selectivity и realistic workload. Tiny fixture не може да докаже index usage или performance. [PostgresAdvancedSqlIT](../src/test/java/bg/hristomanov/education/sql/PostgresAdvancedSqlIT.java) indexAccessMethodsAndOperatorsAreExplicitContracts проверява шест реални access methods в pg_catalog, реални matching rows и отпечатва JSON plan без fragile node/timing assertion.

## Partial, expression и covering index

```sql
CREATE UNIQUE INDEX adv_active_email ON account(lower(email)) WHERE active;
CREATE INDEX adv_covering ON account(active,id) INCLUDE (email);
```

Partial index индексира subset, тук enforce case-insensitive uniqueness само за active accounts. Predicate трябва да бъде доказуем от query при planning; parameterized predicates с generic plan може да не позволят това. Expression index индексира резултат от immutable expression; collation/case-folding трябва да съответстват на domain contract (lower(email) не е универсална Unicode/email identity policy). INCLUDE позволява payload за index-only scan, но MVCC visibility map може да наложи heap fetch; payload не става част от unique key и увеличава index size/write cost.

| Техника | Кога | Кога НЕ | Печалба / цена | Алтернатива |
| --- | --- | --- | --- | --- |
| Partial | малък hot subset, conditional uniqueness | query често извън predicate | по-малък индекс; predicate coupling | full index |
| Expression | stable expression често в predicates | volatile function / inconsistent collation | searchable expression; maintenance/CPU | нормализирана или generated колона |
| INCLUDE | read projection е малка, table relatively stable | широк payload/churn | възможен index-only scan; повече bytes и write amplification | plain index / DTO |

[PostgresAdvancedSqlIT](../src/test/java/bg/hristomanov/education/sql/PostgresAdvancedSqlIT.java) partialUniqueIndexEnforcesBusinessRuleAndExpressionIndexMatchesPredicate: inactive duplicate е позволен, active duplicate → SQLSTATE 23505; проверява actual result и INCLUDE definition. Няма гаранция за index-only plan.

## HOT — защо индексът оскъпява UPDATE

```text
MVCC UPDATE -> new tuple version
   if non-summarizing indexed columns unchanged + free space on same heap page
       -> HOT eligible, reuse index entries via tuple chain
   otherwise -> non-HOT update, additional index maintenance
```

PostgreSQL 17 изключва summarizing indexes (BRIN) от първото ограничение. Не използвай ctid като business ID: физическата tuple location може да се променя. Fillfactor под 100 запазва heap space за future updates; не гарантира HOT, защото размер, dead tuples и actual page space са важни. Monitor delta n_tup_hot_upd/n_tup_upd, n_dead_tup, vacuum и WAL; в тест използваме pg_stat_xact_user_tables за незаписаните в shared memory counters на текущия backend. При повторно използване на същата физическа връзка counters могат да запазят pending стойности от предишна транзакция до stats flush; COMMIT не е гарантиран reset. Изолираме двата UPDATE сценария с отделни физически JDBC connections и explicit zero baseline преди втория UPDATE; не чакаме stats flush. Реалната система трябва да разглежда counters per interval, не lifetime ratio като абсолютен target.

Decision card: HOT/fillfactor настройка има смисъл при измерен frequent UPDATE workload и read/write компромис. Не намалявай fillfactor за всеки append-only table; не махай constraint или essential access path заради HOT. Печелим потенциално по-малко index entries/WAL и cleanup; губим heap density и cache footprint. Алтернативи: премахни само доказано излишни индекси, отдели frequently updated columns, избери друг index/data model.

[PostgresAdvancedSqlIT](../src/test/java/bg/hristomanov/education/sql/PostgresAdvancedSqlIT.java) hotUpdatesDependOnIndexedColumnsAndAvailablePageSpace: 10 малки rows с fillfactor=50; unindexed payload update има HOT counters >0; след indexed status update в отделна физическа връзка и нова транзакция HOT count=0 (10 updates). Първият CI run [46372587854](https://github.com/HristoManov91/education/actions/runs/46372587854) показа 20 вместо 10 updates при reuse на същия backend; това е проблем в изолацията на измерването, не доказателство за грешно HOT поведение. Проверяваме committed payload и нулеви local counters преди втория UPDATE. Без sleeps/retries. Тества механизма, не speedup.

Изход: сравни two access paths с EXPLAIN (ANALYZE, BUFFERS) върху реални разпределения и explain кой write cost приемаш. [VM-04 основи](VM-04-INDEXES-AND-PLANS.md).

Източници: [Vlad index types](https://vladmihalcea.com/postgresql-index-types/) (B-tree/Hash/GIN), [HOT](https://vladmihalcea.com/postgresql-heap-only-tuple-hot-update-optimization/), [PG17 indexes](https://www.postgresql.org/docs/17/indexes.html), [HOT](https://www.postgresql.org/docs/17/storage-hot.html), [statistics](https://www.postgresql.org/docs/17/monitoring-stats.html). GiST/SP-GiST/BRIN, partial/expression/INCLUDE са наши допълнения от официалния PostgreSQL manual.

## Oracle 19c — сравнение на диалектите

Oracle 19c: B-tree, bitmap, function-based и domain indexes имат различен storage/opclass model; няма пряк еквивалент на PostgreSQL USING GIN/GiST/BRIN или INCLUDE. Conditional uniqueness може да се постигне с unique function-based index върху CASE (NULL за inactive); PCTFREE резервира място за растеж на редовете, но **не** е HOT. Oracle използва undo за consistent reads; не търси pg_stat_xact_user_tables или HOT counters. Bitmap indexes обикновено са лош избор за concurrent OLTP updates.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#indexes). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.

## Physical table organization
[VM-04/20](VM-13-NESTED-SQL-AND-IDENTITY.md) distinguishes PG heap + one-time CLUSTER, Oracle heap/IOT and SQL Server clustered rowstore; separate PK/index metadata contract, no universal throughput claim. Oracle manual-only.
