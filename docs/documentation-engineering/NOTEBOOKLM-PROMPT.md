# NotebookLM — Software Documentation Engineering

Зареди [лекцията](https://www.youtube.com/watch?v=A8TBUalnfdc) / предоставения SRT и [DOC-01–06 индекс](README.md), оригиналните статии на автора и source/test файловете. Разграничи авторските позиции, нашите допълнения и real CI evidence.

## Prompt
Обясни на български на Mid+/Senior Java backend developer чрез казуса за export routing. Започни от трудния onboarding и разхода на reverse engineering. Обясни audiences и altitudes като две независими измерения, Docs as Code, expected/implemented/verified, невидимия rationale, alternatives/debt/history/setup и ownership. Покажи защо тестовете не трябва да произлизат от buggy implementation. Сравни CommonMark/GFM, AsciiDoc, Antora, JavaDoc и Diátaxis като допълнителна рамка; защити избора ни да не мигрираме Markdown. Покажи tagged Java snippet, generated site, link regression gate, limitations. Обясни как AI използва canonical context без да измисля решения. Във всяка част: bad/good, trade-offs, evidence, кога не е необходимо. Не приписвай наши примери или резултати на лектора. Завърши с въпрос без готов отговор.

## Active recall
1. Защо self-explanatory code не описва архитектурата?
2. Различи аудитория и altitude; дай пример на една роля в две нива.
3. Защо tutorial, how-to, reference, explanation не са C4 layers?
4. При конфликт spec/code/test кое е expected, кое actual, кое verified?
5. Защо тест, извеждащ threshold от implementation, може да пропусне off-by-one?
6. Какво запазва ADR, което Git diff не показва?
7. Какво е mandatory/optional setup step и как доказваш clean reproduction?
8. Как include tag намалява drift, но не доказва correctness?
9. Защо проверката само на changed Markdown пропуска изтрит target?
10. Кое автоматичният gate не проверява?
11. Какво има в context bundle за agent и как се обработват unknowns?
12. Кога Antora си струва и кога GitHub Markdown е достатъчен?

## Capstone
Вземи [export contract](SPECIFICATION.md), направи onboarding path, decision note, traceability map и change request за прага (без да променяш оригиналния договор без review). Изпълни positive/mutation proof, docs gate и Antora build. Запиши точните версии, резултатите и ограниченията; възстанови всички експериментални промени.
