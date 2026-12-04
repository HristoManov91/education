# SA-HARNESS-09 · Runtime skills, SkillsJars и progressive knowledge

**Лекция 01:48–02:04.** Skill е reusable procedural knowledge. Agent първо вижда name/description, при activation получава instructions и при нужда referenced resources. Това не е system permission, не е executable sandbox и не е същото като MCP tool. SkillsJars позволява packaging на skills/resources като dependency; community library извън Spring AI core.

[Actual SkillsTool test](community-lab/src/test/java/bg/hristomanov/education/harness/community/CommunityToolsTest.java) проверява programmatic fixture: schema description съдържа name, не private body marker; activation връща body, unknown skill не се изпълнява. SkillsJars packaging, classpath scanning и referenced scripts са manual/source study, не твърдим че сме инсталирали или изпълнили външни JAR scripts. При deployment: pin version/checksum, review SKILL.md и всички assets, read-only mount или classpath, explicit allowlist; изпълнение на код само чрез отделна sandbox policy. Never automatically run unknown download/script; [AS-10](../../security/10-SKILLS-SUPPLY-CHAIN.md) покрива supply chain.

Упражнение: дефинирай synthetic skill с name, description, body и reference към локално правило; разграничи activation от actual authorized callback. Сравни token footprint при всички instructions upfront и lazy body disclosure, без да обещаваш точни provider tokens.

[Agent Utils v0.14.0 SkillsTool](https://github.com/spring-ai-community/spring-ai-agent-utils/blob/v0.14.0/docs/tools/SkillsTool.md), [Agent Skills specification](https://agentskills.io/specification).
