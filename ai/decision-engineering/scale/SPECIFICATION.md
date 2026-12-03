# AE-SCALE · Budget and model admission — canonical contract

Наш синтетичен учебен договор, не реална policy на Back Market. Всички пари са цели micro-USD (1 USD = 1 000 000 micro-USD); една budget epoch; 1 process. Цените и usage са fixtures, не фактури на реални providers. Subject, data classification, allowed endpoints, capabilities, cap и approver identity се извеждат от доверена application policy, **не** от LLM или необработен client request.

| ID | Expected behavior |
| --- | --- |
| SC-01 | Quote = ceil((inputTokens × inputMicrosPerMillion + outputTokens × outputMicrosPerMillion) / 1 000 000). Reject negatives и long overflow; no floating point. |
| SC-02 | За всеки request атомарно резервирай максимума едновременно по USER, TEAM и PROJECT. Unknown scope → error, insufficient available → отказ без partial hold. Available = limit − spent − reserved. |
| SC-03 | Concurrent reservations не могат да надпишат общата наличност. Reservation ID е уникален, не се преизползва. |
| SC-04 | RESERVED → DISPATCHED → SETTLED; RESERVED → RELEASED. Claim dispatch най-много веднъж. Release само преди dispatch; timeout/unknown outcome след dispatch запазва hold до reconciliation. |
| SC-05 | Settlement използва независимо потвърден actual cost; освобождава hold и отчита целия actual във всички scopes. Повторение на същия settlement е idempotent; различен actual се отказва. Ако actual надхвърли cap, не скриваме дълга; отрицателен available блокира нови admissions, включително zero-cost. |
| SC-06 | Положително extension към конкретен scope, уникален grant ID, reason, authorized approver; забранено собствено user self-approval. Team/project limits остават независими. |
| SC-07 | Route само към allowlisted endpoint с validated capability. PUBLIC: allowlist/capability; INTERNAL: допълнително EU и zeroRetention; RESTRICTED: no external route. Тази policy е учебна, не правно заключение. |
| SC-08 | От eligible models избери най-ниска ceiling quote; tie-break endpoint ID; резервирай преди admission. Няма fallback към забранена capability/region/retention. |
| SC-09 | Max attempts на trusted task ID, неизменен task contract, нов ID за всяка attempt. Не допускай retry докато предишният outcome е неизвестен; terminal release/settlement позволява следващ опит до лимита (решението дали е нужен retry е на външния workflow). |

## Worked independent examples

- Rate: input 100 000 micro-USD/million, output 200 000; cap 100/100 → 30 micro-USD; 1/1 при rate 1/1 → ceil = 1. Не извличай expected от production formula.
- Shared team 100; Alice и Bob имат отделни user лимити 100, project 200. Паралелни holds по 60: точно един accepted, team reserved 60.
- Reservation 70 при cap 100; actual 45 → spent 45, reserved 0, available 55. Ако actual 120 → available −20; отказ на нови заявки.
- Internal complex task: small EU validated само SIMPLE, cheap non-EU, large EU ZDR validated COMPLEX, quote 150; при budget 149 → отказ, не downgrade. При 150 → large.

**Граница:** ledger пази admission invariants в една JVM; няма persistence, expiry, provider idempotency, multi-period billing, cryptographic auth, invoice verification, действително token cap enforcement или audit retention. Глобалната approver allowlist е учебна (не per-scope RBAC), изисква се trusted authorization boundary. Retry limit не спира нов логически task с друг ID; ID трябва да се генерира и контролира от orchestration runtime. Реалното обвързване на actual с provider invoice и tariff/version е отговорност на адаптера. Не обещаваме абсолютен hard spending limit при неизвестна външна цена/usage. [Tests](../lab/src/test/java/bg/hristomanov/education/ai/budget/BudgetLedgerTest.java) · [Routing tests](../lab/src/test/java/bg/hristomanov/education/ai/budget/ModelRoutingGatewayTest.java).
