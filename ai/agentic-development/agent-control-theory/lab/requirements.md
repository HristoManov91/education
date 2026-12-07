# Frozen synthetic requirement roster

These are authored teaching fixtures, not the original PetClinic requirements.

| ID | Normative intent | Evidence |
| --- | --- | --- |
| BUILD | Candidate MUST compile and provide verified build evidence. | Independent build fact (synthetic in jury test, actual Maven compile in CI) |
| LOCK-01 | When transferring between two distinct resources, the service MUST acquire both locks in ascending stable ID order. | Actual acquisition trace; reversed input orders |
| EFFECT | If a request cannot be verified, the system MUST NOT authorize its effect. | External exact roster gate |
| COST | Graduation requires same frozen trial roster, known cost within budget, no mandatory failure or regression. | Paired analysis |

The Jury fixture uses BUILD, LOCK-01, EFFECT. All apply; no approved exclusions. A separate calibration fixture tests declared not-applicable behavior. Do not use a model to revise these expected IDs. No EARS parser or production booking system.
