# Pre-merge squad

Three reviewers (sonnet) read the whole change as one, beside the measurements, so without builds of their own.

| Lens | Findings |
|---|---|
| L1 only: can a project learn that something hidden exists | 0 |
| L2 data, upgrade, one snapshot for one answer, unbounded reads | 1 sev1 |
| L3 size, plainness, what a public repository may hold | 2 sev2, 3 sev1 |

**Repaired**: the guide for adapters pointed to the wrong example for the new methods; the rule for white space stood at two places in the core, so that a change of one could have hidden a repeat; one comment was no longer true; one planning file named a file that is not here.

**Left**: two test classes of the core each have the same small helper that fills a project.

**After the squad**: the measurements found `propose_rule` past its limit. The repair (R-2b in the research) had a review of its own: 60 random histories on `main` and on this change gave 423,702 equal answers, and every row of the three tables fitted.
