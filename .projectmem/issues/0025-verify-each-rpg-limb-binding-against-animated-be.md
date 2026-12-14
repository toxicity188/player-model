# #0025 Verify each RPG limb binding against animated BetterModel steve. Static gallery rotates only four distal limbs and cannot demonstrate chest/waist inheritance.

- 2026-12-14T15:29:03Z `issue`: Verify each RPG limb binding against animated BetterModel steve. Static gallery rotates only four distal limbs and cannot demonstrate chest/waist inheritance.
- 2026-12-14T15:35:04Z `attempt`: BetterModel 3.8.0 roll moved all 12 limbs. First child layer probe reported up to 1.2201983 blocks of discrepancy over 90 ticks. Inspect interpolation and actual client. (failed)
- 2026-12-14T15:40:10Z `attempt`: Create paired skin and equipment children under each animated pivot. All three suits × twist, salute, stride and roll reported 12 changed local rotations, max layer position delta 0.0. (worked)
- 2026-12-14T15:40:18Z `fix`: MCTest 26.4 observed actual BetterModel 3.8.0 motion. Both layers follow 12 tag-matched steve pivots including pc_chest in one DummyTracker. Each of 12 animated scenes passed 90-tick sampling.
