# DD-01 · Design Debt, Model Entropy и Conceptual Integrity

Аудитория: разработчик/архитект, който оценява промяна на домейн модел. Източник: [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU), 02–11 и 14–16 min. Архитектурен workshop.

## Вход
Search филтрира минали отплавания; същата логика е преизползвана от booking history и историята изчезва. Поправката засяга несвързани use cases. Следващите промени изискват все повече код и тестове.

Авторите наричат design debt компромис на модела за по-бърза доставка, а accidental design debt — следствие от погрешни решения, които увеличават coupling (зависимост), намаляват cohesion (свързаност) и надеждност. Technical debt и design debt могат да се припокриват; не твърдим, че първото е само остарели библиотеки. Entropy е тяхната метафора за натрупана сложност, не математическа метрика.

```mermaid
flowchart LR
  A[New need] --> B[Stretch old model]
  B --> C[Model tension]
  C --> D[Accidental debt]
  D --> E[Rigidity and regressions]
  E --> B
```

Conceptual integrity означава понятията да запазят смисъла си. Crystallized tension е компромис, който вече определя как следващи features трябва да бъдат реализирани. Не всяко ново поле е tension: ако е част от същата отговорност и invariant, може да е разумно.

## Bad → good
Bad: EventStorming само за потвърждение на стария модел; KISS/DRY/YAGNI като аргумент да не оспорваме модела. Good: business need → exploration → candidate concepts → независими acceptance examples → сравнение на existing/new model. Не изхвърляй инженерните принципи; прилагай ги спрямо проблема, а не механично. [DD-02](02-INTRINSIC-COUPLING.md) показва регресия и разделяне.

## Decision contract
Кога: повтарящи се несвързани регресии, голям change surface, нарастващо време за прости rules. Кога НЕ: единичен bug или промяна с ясен локален owner. Полза: по-добро обяснение на root cause; цена: domain discovery, миграция и риск. По-просто: локален refactor ако моделът е правилен. Evidence: incident/PR history, domain examples и тестове, не брой класове. Изход: преди поправката проверяваме дали Search и Booking всъщност решават различни проблеми.

## Източници
- [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU); [Cunningham](https://wiki.c2.com/?TechnicalDebt).
- [Existing architecture decisions](../../hexagonal-architecture/P2-ARCHITECTURE-DECISIONS.md), [AI refactoring](../../../../ai/decision-engineering/03-AI-REFACTORING.md).
