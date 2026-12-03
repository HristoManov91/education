# Учебна спецификация — избор на export маршрут

> **Примерна договорена политика (fixture), не изискване на реален клиент.**

Нормативният договор с ID EXP-01–03 е в [export-contract.adoc](antora-lab/content/modules/ROOT/partials/export-contract.adoc). Това е **единственият нормативен текст** за правилата и числовите граници. Antora включва директно същия файл в [policy-reference.adoc](antora-lab/content/modules/ROOT/pages/policy-reference.adoc). Този Markdown документ е вход към него, не втори договор.

Контекст: отчети с различен обем се насочват към различен route. Праговете са авторски fixture, а не измерена capacity граница. Няма DB, queue, permissions или изпълнение на отчет.

При промяна на бизнес праг първо актуализирай одобрения договор с rationale, после implementation и независимите тестове, накрая показаните примери. Разминаване се анализира, не се изглажда механично.

## Traceability (проследимост)
- [Очаквано поведение — нормативна спецификация EXP-01–03](antora-lab/content/modules/ROOT/partials/export-contract.adoc)
- [Реализирано поведение — ExportPolicy.java](antora-lab/content/modules/ROOT/examples/ExportPolicy.java)
- [Проверено поведение — ExportPolicyProof.java](antora-lab/src/test/java/ExportPolicyProof.java)
- [Положителен и отрицателен build](antora-lab/verify-policy.sh)
- [DOC-02: спецификация преди код](02-SPECIFICATION-FIRST.md)
