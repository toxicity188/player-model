# #0037 Rig conversion counted player_root as a limb (80 groups vs 75). Keep root as an untagged transform only.

- 2026-12-14T21:14:06Z `issue`: Rig conversion counted player_root as a limb (80 groups vs 75). Keep root as an untagged transform only.
- 2026-12-14T21:14:24Z `attempt`: Excluded player_root from attachment expansion while retaining its children. (worked)
- 2026-12-14T21:14:26Z `fix`: pm_player.bbmodel passed group count 75 and 12 UUID animators per clip.
