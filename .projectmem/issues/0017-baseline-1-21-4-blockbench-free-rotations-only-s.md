# #0017 Baseline 1.21.4 Blockbench free rotations only share identical fixed angles. Optimize per-limb display groups using BetterModel quaternion covers and verify final geometry.

- 2026-12-14T14:10:04Z `issue`: Baseline 1.21.4 Blockbench free rotations only share identical fixed angles. Optimize per-limb display groups using BetterModel quaternion covers and verify final geometry.
- 2026-12-14T14:15:44Z `attempt`: Ported quaternion seeds, sign-invariant cells, deduplicated feasible rows, greedy and branch-and-bound cover to baseline Blockbench. Initial regressions showed 7 and 3 groups. Both now pass with 2 and 1 groups. (worked)
- 2026-12-14T14:15:50Z `fix`: CubeRotationTest verifies all 24 transformed corners against 26.4 native XYZ for a rotated three-ray crest. Both new tests and six existing BlockbenchTest cases passed.
