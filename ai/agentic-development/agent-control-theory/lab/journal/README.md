# Actual Journal 1.9.0 round-trip

`mvn -B test`. Test creates target/act-evidence/journal (fresh synthetic store), records two separate runs of tool events, closes each run, creates new JsonFileStorage and reloads by exact IDs. Exports only run labels, ordinal and tool name from reloaded objects to events.tsv. No raw provider transcripts or measured costs. A separate Python process reads the TSV, verifies roster/ordering, counts transitions and checks expected positive/negative fixture. Run data is synthetic, artifacts can be inspected. This is not a 2.x parser or provider capture adapter.
