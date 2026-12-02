# P2 · DOC-04 — AsciiDoc & Antora: документация, която се генерира от source

> [Лекция](https://www.youtube.com/watch?v=A8TBUalnfdc), ~13–39 min. Авторът демонстрира includes/tagged code, variables, callouts и diagrams-as-code и препоръчва Antora. Нашият изпълним lab е минимален и не е оригиналният demo. Antora 3.1.15 (проверима pinned версия от 3.1 документацията; не твърдим, че е latest), Node 22 в CI, JDK 25 за Java.

## Вход

Java method се копира в Markdown и шест месеца по-късно се променя. Документът показва старото условие. Дори коригиран snippet може да описва грешен алгоритъм. Затова отделяме source synchronization от business correctness.

Bad: копирани примери, ръчно пренасяне в wiki, diagrams като screenshots. Good: Git-reviewed text, includes на exact source regions, xrefs (cross references), versioned content, generated site, independent tests.

## Кога кой формат

| Подход | Предимство | Ограничение |
| --- | --- | --- |
| CommonMark/GFM + GitHub | прост, native preview, Mermaid и малко tooling | GFM/CommonMark са конкретни стандартизирани диалекти, не всеки renderer поддържа същите features; native Markdown няма include directive |
| AsciiDoc + Asciidoctor | include, tags, attributes, crossrefs, callouts | richer syntax, conversion tooling |
| Antora + AsciiDoc | component/version-aware catalog и site generation от Git | Node toolchain, UI, CI и publishing governance |
| reStructuredText + Sphinx | често подходящ за Python/reference ecosystems | различен authoring workflow; не внедряваме |
| JavaDoc / OpenAPI | API-specific reference | не заменя architecture, tutorial, rationale |

Лекторът силно предпочита AsciiDoc. Не приемаме „Markdown няма стандарт“ буквално: CommonMark и GFM имат спецификации. Изборът на Education: **без миграция** на Markdown, само този lab за по-богатата техника.

## README → code → render

| Файл | Роля |
| --- | --- |
| [export-contract.adoc](antora-lab/content/modules/ROOT/partials/export-contract.adoc) | canonical specification partial |
| [ExportPolicy.java](antora-lab/content/modules/ROOT/examples/ExportPolicy.java) | компилиран Java source и tag export-route |
| [policy-reference.adoc](antora-lab/content/modules/ROOT/pages/policy-reference.adoc) | включва двата canonical артефакта |
| [antora.yml](antora-lab/content/antora.yml), [nav.adoc](antora-lab/content/modules/ROOT/nav.adoc) | component version и navigation source |
| [playbook](antora-lab/antora-playbook.yml), [package.json](antora-lab/package.json), [minimal UI](antora-lab/ui/layouts/default.hbs) | generator configuration; UI има минимални links по page.navigation/page.versions, без production search и rich selector |
| [build-site.sh](antora-lab/build-site.sh), [verify-site.py](antora-lab/verify-site.py) | реален versioned HTML build, проверка на code/links |

Tagged Java region: start comment // tag::export-route[]; end comment // end::export-route[]. В Antora използваме resource family example$, не arbitrary filesystem include.

```asciidoc
[source,java]
----
include::example$ExportPolicy.java[tag=export-route,indent=0]
----
```

Отделен partial се включва чрез include::partial$export-contract.adoc[]. Външните crossrefs са отделно от include; Antora намира resource според component/version/module/family.

```bash
# Root на education; Node/npm, Git, Python 3; за Java proof JDK 25.
bash docs/documentation-engineering/antora-lab/verify-policy.sh
bash docs/documentation-engineering/antora-lab/build-site.sh
# По избор запази HTML в нова несъществуваща директория:
bash docs/documentation-engineering/antora-lab/build-site.sh /tmp/education-antora-site
```

Скриптът създава disposable Git content repo с v1 и v2, компонент education-export, versions 1.0/2.0. И двата intentionally използват същия договор: доказваме version routing, не policy migration. UI е локален минимален Handlebars layout с navigation/version links, без remote theme download. npm install на exact top-level antora 3.1.15 изисква registry; няма committed transitive lockfile поради ограничен local registry access. Не твърдим reproducible supply chain; за production commit reviewed lockfile и npm ci, проверени зависимости и publishing approvals. Няма промяна на Git history на основния repository.

Proof: две version directories, actual generated HTML, двупосочни links, точен included Java region. Antora failure_level: warn. [DOC-02](02-SPECIFICATION-FIRST.md) доказва behavior, [DOC-05](05-QUALITY-GATES.md) проверява Markdown copy. Renderer success сам не доказва вярна спецификация или коректно поведение. Mermaid остава за GitHub; PlantUML/Kroki/diagram extensions са описани в оригиналния източник, не са инсталирани или изпълнени тук.

## Decision contract

Кога: versioned product docs, много споделени примери и multi-component navigation. Кога НЕ: малък repo със стабилен GitHub README и малко includes; цена: Node/toolchain, authoring, UI, accessibility и hosting. Печалба: автоматичен assembly и version-specific context. По-просто: relative links + tagged snippet gate в Markdown. Изход: source update достига до generated page при rebuild, а грешен source пак трябва да се засече от business tests.

## Оригинални източници
- [Christian Heitzmann — Devoxx 2026](https://www.youtube.com/watch?v=A8TBUalnfdc); [авторска Antora статия](https://www.simplexacode.ch/en/blog/2025/10/the-asciidoc-documentation-generator-antora/), [Markup Languages](https://www.simplexacode.ch/en/blog/2024/03/markup-languages-in-software-documentation/).
- [Antora 3.1 install](https://docs.antora.org/antora/3.1/install/install-antora/), [content repositories](https://docs.antora.org/antora/3.1/content-source-repositories/), [examples](https://docs.antora.org/antora/3.1/examples-directory/), [local UI bundle](https://docs.antora.org/antora/3.1/playbook/ui-bundle-url/), [failure level](https://docs.antora.org/antora/3.1/playbook/runtime-log-failure-level/).
- [AsciiDoc include tags](https://docs.asciidoctor.org/asciidoc/latest/directives/include-tagged-regions/), [CommonMark](https://spec.commonmark.org/0.31.2/), [GFM](https://github.github.com/gfm/).
