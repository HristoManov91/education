# NotebookLM — Application Security & Software Supply Chain (SEC-01–08)

## Подготовка
Зареди [оригиналното видео](https://www.youtube.com/watch?v=Upd5ZqUn1qY) или предоставения SRT и [общата карта](SECURITY-CURRICULUM.md). За подробностите използвай оригиналните източници в осемте глави и съответните source/test файлове; не представяй продуктовите твърдения от лекцията като независимо доказани.

## Prompt за аудио урок на български
Обучавай Java backend developer от Mid+ към Senior. Започни от API за документи с Spring Security, PostgreSQL/Oracle, Redis, Maven, CI/CD и AI coding agent. За всеки слой обясни реалния риск, защо наивният подход изглежда разумен, по-добрия контрол, ограниченията, negative test и production decision. Не давай инструкции за атака срещу реални системи. Разграничи концепция, версия, изпълнен тест, manual runbook и непроверена хипотеза. 
1. OWASP 2025 и fail-closed при timeout/null, authentication ≠ business authorization.
2. DB runtime/migration users, PG17 vs Oracle19c grants/DDL, Redis ACL и NetworkPolicy.
3. DevSecOps: scanners, доверителни граници на CI, commit vs deployed digest.
4. Maven: effective POM, repository routing, Enforcer, version pinning, dependency confusion, cooldown, неизменност.
5. Checksum vs signature vs trusted signer vs provenance; signed JAR ≠ safe code.
6. Structured events, bounded detector, false positives, SIEM, incident response.
7. CVSS/EPSS/KEV/reachability/VEX: evidence → decision → remediation, не suppression.
8. AI-generated code и зависимости, deterministic approval, cloud posture и attack paths.
Завърши всяка тема с practically reviewable checklist и два въпроса, без отговорите им предварително. Разграничи PostgreSQL real IT и Oracle manual. Не представяй аудио като изпълнен тест.

## Active recall — 12 задачи
- Permission service връща timeout, какъв е response contract и как доказваш липса на write?
- Защо runtime user не е owner дори ако няма явно GRANT ALTER?
- Какво се променя между PG17 и Oracle19c при provisioning и DDL rollback?
- Redis user може GET, но не друг key: кои две отрицателни проверки са необходими?
- Зелена CI проверка се отнася до различен digest: какво решение вземаш?
- Защо Enforcer не е pre-download firewall? Какво проверява repository manager?
- Как различаваш signed JAR от JAR с доверен signer и добавен unsigned entry?
- Какво губиш при fixed window detection вместо sliding/event-time?
- Как се отделя pseudonymous event ID от PII/token?
- CVSS 9.8 без потвърден reachability vs 7.5 KEV на публична услуга: как триажираш?
- Кое VEX evidence е валидно за друга версия/digest?
- Какво не може да докаже CNAPP dashboard или AI reviewer?

## Capstone
Начертай service/data/CI trust boundaries. Избери 5 контролни инварианта и свържи всеки с положителна и отрицателна проверка. За всеки напиши owner, risk, remediation, evidence date, residual risk и expiry. Изпълни локалните тестове от съответните глави. Отделно запиши кои ръчни проверки изискват Oracle, CNI, SIEM или cloud среда. Това е учебна задача, не production penetration test.
