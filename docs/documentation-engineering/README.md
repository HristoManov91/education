# P1 · Software Documentation Engineering — DOC-01 → DOC-06

> [Christian Heitzmann — Why Documentation Won’t Write Itself—and AI Won’t Save You](https://www.youtube.com/watch?v=A8TBUalnfdc), Devoxx 2026; предоставен английски auto-generated SRT (~50 min). Timestamps са приблизителни. Учебният export казус, decision matrix, CI gate, Diátaxis допълнението и практическите правила са наша адаптация, а не оригиналният demo. Не е установен точният URL на ZIP файла със слайдовете от субтитрите; оригиналните статии са свързани по-долу.

## Вход: нов инженер наследява backend система

Новият колега получава Java repository и wiki с остаряла setup инструкция. Кодът показва какво прави методът, но не защо е избран конкретен бизнес праг. AI агентът може да обясни редовете, но няма договорените правила и отхвърлените алтернативи. Ако използваме implementation като единствен нормативен източник, тестовете могат да узаконят бъг.

Целта: знанието да бъде **предоставено** чрез ясен вход, а не реконструирано от tickets, чатове и git archaeology при всяко onboarding. Документацията е engineering deliverable, не автоматично следствие от генерирането на код.

| Етап | Основна глава | Източник (прибл.) / доказателство |
| --- | --- | --- |
| DOC-01 | [Audiences, altitudes, Docs as Code](01-DOCUMENTATION-ENGINEERING.md) | 00–19, 30–39 min; decision guide и onboarding упражнение |
| DOC-02 | [Specification-first, intended vs observed](02-SPECIFICATION-FIRST.md) | 45–47 min; Java proof с 11 cases и отрицателна мутация |
| DOC-03 | [Document the invisible: decisions & debt](03-DECISIONS-HISTORY-DEBT.md) | 07–09, 42–45 min; ADR и debt/recovery workshop |
| DOC-04 | [AsciiDoc & Antora isolated lab](04-ASCIIDOC-ANTORA.md) | 13–39 min; реален Antora 3.1.15 build на две synthetic версии |
| DOC-05 | [Documentation quality gates](05-QUALITY-GATES.md) | Docs as Code + tagged includes; наше допълнение: 16 Python tests и CI regression gate |
| DOC-06 | [AI-ready documentation](06-AI-READY-DOCUMENTATION.md) | 39–50 min; task contract, проверка и handoff; без live LLM |

## Един казус — един нормативен договор

- [Specification entry](SPECIFICATION.md) → [единствен нормативен AsciiDoc partial EXP-01–03](antora-lab/content/modules/ROOT/partials/export-contract.adoc).
- [Java implementation](antora-lab/content/modules/ROOT/examples/ExportPolicy.java) → [независим test oracle](antora-lab/src/test/java/ExportPolicyProof.java) → [positive и mutation proof](antora-lab/verify-policy.sh).
- [Antora content page](antora-lab/content/modules/ROOT/pages/policy-reference.adoc) включва директно canonical partial и tagged Java source, а [DOC-02](02-SPECIFICATION-FIRST.md) демонстрира същия фрагмент с проверка срещу source.
- [Markdown gate](quality/doc_gate.py), [negative tests](quality/test_doc_gate.py), [baseline script](quality/check-against-base.sh), [CI](../../.github/workflows/documentation-quality.yml).

## Какво приемаме в Education

Запазваме GitHub Markdown/GFM като основен формат (малък migration cost, IntelliJ/GitHub, работещи линкове и Mermaid). Авторът предпочита AsciiDoc и изрично не препоръчва Markdown или Confluence. Това е неговата аргументирана позиция, не универсално доказателство, че тези инструменти са неподходящи. При нас AsciiDoc/Antora е отделен lab; няма wholesale миграция, публикуване или нов mandatory site за читателя.

[Style guide](../DOCUMENTATION-STYLE-GUIDE.md) · [Review checklist](../DOCUMENTATION-REVIEW-CHECKLIST.md) · [Learning module template](../LEARNING-MODULE-TEMPLATE.md) · [AI project setup](../../ai/agentic-development/PROJECT-SETUP-GUIDE.md) · [NotebookLM и active recall](NOTEBOOKLM-PROMPT.md).

## Как доказваме и какво НЕ доказваме

```bash
# От root на education; JDK 25, Git, Python 3; Node/npm само за Antora:
bash docs/documentation-engineering/antora-lab/verify-policy.sh
python3 -m unittest discover -s docs/documentation-engineering/quality -p 'test_*.py'
# Посочи реалния baseline (например origin/main преди промяната).
bash docs/documentation-engineering/quality/check-against-base.sh origin/main
bash docs/documentation-engineering/antora-lab/build-site.sh
```

CI проверява реални Java cases, именуван failure при мутация, Markdown link regressions, snippet drift и генериран HTML, не качество на всички твърдения. Външни HTTP линкове, GitHub fragment slug semantics, пълен Markdown parser и production documentation site не се заявяват за проверени. Исторически счупените линкове не се скриват: показва се брой, новите regressions блокират PR. Antora npm dependencies изискват registry достъп; pinned top-level версия не е пълен lockfile. DOC-01/03/06 са workshop/decision guides.

## Оригинални източници

- [Лекцията, Devoxx 2026](https://www.youtube.com/watch?v=A8TBUalnfdc), предоставен SRT.
- Christian Heitzmann: [Javadoc with Style](https://www.simplexacode.ch/en/blog/2023/05/javadoc-with-style/), [Markup Languages in Software Documentation](https://www.simplexacode.ch/en/blog/2024/03/markup-languages-in-software-documentation/), [The AsciiDoc Documentation Generator Antora](https://www.simplexacode.ch/en/blog/2025/10/the-asciidoc-documentation-generator-antora/).
- [C4 Model](https://c4model.com/), [GitLab documentation style guide](https://docs.gitlab.com/development/documentation/styleguide/), [Agile Manifesto](https://agilemanifesto.org/).
- [CommonMark 0.31.2](https://spec.commonmark.org/0.31.2/), [GFM specification](https://github.github.com/gfm/), [Antora 3.1 docs](https://docs.antora.org/antora/3.1/), [AsciiDoc language](https://docs.asciidoctor.org/asciidoc/latest/).
- Допълнителен независим модел: [Diátaxis](https://diataxis.fr/start-here/) — четири потребителски цели, различни от двете измерения audiences/altitudes.
