# AI Engineering — curriculum navigation

Учебният ред е по концепция, не по хронология на лекциите. Не местим работещите лаборатории.

- [Concept index](CONCEPT-INDEX.md): 79 concept entries, canonical owner / extension / gap.
- [Learning roadmap](LEARNING-ROADMAP.md): 19 thematic tracks, prerequisites and known gaps.
- [Module inventory](MODULE-INVENTORY.md): 29 module roots, 279 lesson paths and 33 source IDs.
- [Consolidation audit](CONSOLIDATION-AUDIT.md): overlap decisions and limitations.
- [Source register](../SOURCE-REGISTER.md): original sources and evidence.
- [Maintenance policy](../KNOWLEDGE-MAINTENANCE.md): future intake.

`catalog.json` is the canonical navigation data, not a second copy of technical theory. Update it with new material, regenerate indexes using `python3 ai/curriculum/verify.py --write`, then run `python3 ai/curriculum/verify.py` from repository root. CI refuses missing modules/numbered chapters/source IDs, invalid targets, duplicate IDs, prerequisite cycles and stale pages. A concept may lack an owner only when its track is partial/gap. Existing lesson IDs and lab paths remain stable. Learning status is independent of CI and personal mastery.
