# #0016 Blockbench slot traversal requires direct enum-named limbs and cannot bind nested BetterModel tags, combine dyed prefixes or merge repeated limb groups.

- 2026-12-14T13:54:14Z `issue`: Blockbench slot traversal requires direct enum-named limbs and cannot bind nested BetterModel tags, combine dyed prefixes or merge repeated limb groups.
- 2026-12-14T13:58:25Z `attempt`: Added PlayerLimb.tag() and recursive prefix traversal. Both new failure cases reproduced first. All five BlockbenchTest cases passed after the change with legacy assets. (worked)
- 2026-12-14T13:58:28Z `fix`: BlockbenchTest now verifies nested PC and ph groups, inherited rotation and UVs, same-limb siblings, tint isolation, conflicts and unbound cubes. All five tests pass, including the original example fingerprint.
