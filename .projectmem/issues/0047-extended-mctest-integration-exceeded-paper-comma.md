# #0047 Extended MCTest integration exceeded Paper command pacing at /pmtest texture chest rpg:dusk. Keep normal server limits.

- 2026-12-14T22:18:51Z `issue`: Extended MCTest integration exceeded Paper command pacing at /pmtest texture chest rpg:dusk. Keep normal server limits. [verification/mctest/control.mjs]
- 2026-12-14T22:19:11Z `attempt`: Space manual commands by 24 client ticks, capture unarmored rest before animation and switch a second cape on reload. (partial)
- 2026-12-14T22:21:59Z `fix`: Full integration passed with 24 ticks per command. UUIDs stayed stable for 62 and 68 displays and malformed reload recovered.
