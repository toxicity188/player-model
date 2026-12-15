# #0052 Single original cape bone received the chest offset but BetterModel 3.8.0 did not send idle transform. CapeComparison.java:46 failed.

- 2026-12-15T06:13:58Z `issue`: Single original cape bone received the chest offset but BetterModel 3.8.0 did not send idle transform. CapeComparison.java:46 failed.
- 2026-12-15T06:19:49Z `attempt`: Play a neutral cape_rest keyframe on chest offset changes in Preview. Existing cape bone moved in MCTest side view. (worked)
- 2026-12-15T06:20:45Z `fix`: CapeComparison passed across three legacy views. Authored a short neutral pose on the existing cape bone to transmit the 16 px offset and reset. No extra display.
