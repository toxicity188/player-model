# #0048 Explicit glint=true on native skeleton skull produced no visible difference in MCTest at y=170. Test HEAD on a compiled helmet and document client special rendering.

- 2026-12-14T22:21:35Z `issue`: Explicit glint=true on native skeleton skull produced no visible difference in MCTest at y=170. Test HEAD on a compiled helmet and document client special rendering. [verification/CapeComparison.java]
- 2026-12-14T22:24:33Z `attempt`: Used an iron helmet for HEAD and sampled four non-overlapping image bands. First LEGS band crossed chest at y=416. Moved it inside leggings to y=460. (worked)
- 2026-12-14T22:24:36Z `fix`: CapeComparison passed independent HEAD, CHEST, LEGS, FEET glint on armor. Native skull shows no visible enchantment and remains a documented client limitation.
