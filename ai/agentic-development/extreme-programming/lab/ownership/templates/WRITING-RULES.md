# Writing rules

- State which component/file/method performs which action, why, and what follows.
- Separate observed facts, interpretation, unknowns, and proposed actions. Cite exact source or test for behavior claims.
- Prefer short direct sentences, meaningful names, concrete examples, and domain language. Avoid vague pronouns, unexplained abbreviations, artificial verbosity and redundant comments.
- Preserve exceptions and version/database distinctions. Do not replace technical precision with simplified but false prose.
- Before a phase receipt or walkthrough, re-read this file as guidance, not authority to change code. Use human review to confirm clarity.

Bad: The other config wins. Better: The test loads test.yml; the patch changes app.yml, so that test never reads the changed value. Verify actual paths before asserting this in a real project.
