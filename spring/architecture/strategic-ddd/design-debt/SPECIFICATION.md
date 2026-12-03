# Учебен договор — Cruise search, selection and booking

Това е **авторска учебна адаптация**, вдъхновена от [лекцията](https://www.youtube.com/watch?v=SoWgxHeAPGU), не оригинален код или реална спецификация на cruise оператор. Валутата е EUR, цените са цели евроцентове. Няма inventory reservation, payment, authentication или real-time pricing. Java 25; persistence contract е отделен.

| ID | Нормативно очакване |
| --- | --- |
| DD-S01 | Search връща само предложения с departure строго след зададеното now; историята на резервациите не използва този филтър. |
| DD-S02 | Всяко предложение има непразно ID, посока, дата и неотрицателна цена. |
| DD-S03 | Selection допуска най-много една тарифа за всяка посока; замяна не променя предишния immutable snapshot. |
| DD-S04 | Selection е завършен само при OUTBOUND и INBOUND; total е точният сбор с overflow rejection. |
| DD-S05 | Booking creation изисква завършен Selection и пази snapshot на избора/цената. По-късни search/selection промени не променят историята. |
| DD-S06 | Booking започва PENDING; от PENDING може да стане COMPLETED или CANCELLED. COMPLETED и CANCELLED са terminal за този опростен договор. Невалиден преход се отказва. |
| DD-S07 | Legacy migration приема само недвусмислени selected flags: дублирана посока се отказва, а незавършен избор остава draft. Не избира произволна тарифа. |
| DD-S08 | Persistence: една selection row за (selection_id, direction), non-null fields, валидни direction/price; conditional booking transition от PENDING с expected version. При конкурентни transitions максимум един печели. |

DD-S06 е нарочно ограничен модел: реална резервация може да допуска cancellation след confirmation, refunds и exchanges. Това изисква отделен одобрен lifecycle, не механично копиране на примера.

[Java implementation](src/main/java/bg/hristomanov/education/designdebt/CruiseModels.java) · [independent acceptance tests](src/test/java/bg/hristomanov/education/designdebt/CruiseModelsTest.java) · [DB proof](../../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresDesignDebtIT.java).
