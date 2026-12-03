# DD-06 · Model Mitosis & Evolutionary Refactoring

Аудитория: maintainer на legacy model. Текущата лекция (48–49 min) препраща към отделната [Model Mitosis лекция](https://www.youtube.com/watch?v=VO6BSb52K5g). Следващият migration sequence е **наша адаптация**, не пълен разбор на второто видео.

## Вход
Един Search payload съдържа selection flags и booked history. Big-bang rewrite рискува загуба на legacy records. Искаме постепенно да направим implicit model explicit.

1. Запиши current behavior и approved invariants отделно; characterization tests не узаконяват бъг.
2. Открий field/behavior clusters и нов concept (Selection). Изгради чист model и независими tests.
3. Translate legacy snapshot чрез explicit mapping; conflicting selected flags → reconciliation, не silently choose last.
4. Introduce compatibility boundary; shadow comparison върху разрешени/анонимизирани fixtures. Един authoritative writer; ако dual write е необходимо, дефинирай consistency/rollback и recovery.
5. Migrate read consumers, then write ownership; version/compatibility, monitoring, rollback point. Remove obsolete representation едва след доказана липса на consumers.

[Migration code](src/main/java/bg/hristomanov/education/designdebt/CruiseModels.java) (migrate) и [tests](src/test/java/bg/hristomanov/education/designdebt/CruiseModelsTest.java) доказват unambiguous migration, duplicate rejection и incomplete draft. Не реализираме live dual-write, schema backfill, rollback на deployment или production migration. За DB expand/contract виж [Flyway](../../../../database/sql-labs/docs/VM-25-FLYWAY-MIGRATIONS.md) и [DB comparison](04-VALID-DOMAIN-MODEL.md). Feature flag може да е временно безопасно средство, не permanent compensation.

## Decision contract
Кога: obsolete model с активни consumers и миграционен риск. Кога НЕ: trivially replaceable local class. Gain: малки reversible steps и evidence; cost: temporary adapters, comparison, data reconciliation. По-просто: atomic local refactor при малък blast radius. Proof: mapping tests; реален backfill се проверява на съответния DB. Изход: запазваме валидните избори и отказваме ambiguous data, вместо да пренасяме design debt.

## Източници
- [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU); [Model Mitosis](https://www.youtube.com/watch?v=VO6BSb52K5g); [AI refactoring](../../../../ai/decision-engineering/03-AI-REFACTORING.md).
