# NotebookLM — audit lifecycle

Import [lesson](docs/VM-27-ENTITY-LISTENERS-AUDITING.md), [exercises](EXERCISES-AUDIT-LIFECYCLE.md), model/tests and original linked sources. Bulgarian backend dialogue: callbacks, actor provenance, Spring Data Auditing, modern Hibernate generator vs historical GeneratorType, Envers actor and validity revisions, delete and rollback, bulk/native bypass, DB trigger vs CDC/outbox. Discuss Oracle19c vs PG17 time/identity/rollback. Separate actual CI evidence from manual Oracle and untested Spring Data Envers repository API. No performance numbers.

AJ3: обясни разликата между UPDATE, flush, commit и revision с two-flush примера; включи as-of към глобална ревизия на друга entity, half-open интервал, допълнителния write на validity, история при delete и отделната нужда от domain audit event. Позовавай се на оригиналната Envers статия от 2017 и актуалния 7.4 API; Oracle manual-only, новият тест чака CI.
