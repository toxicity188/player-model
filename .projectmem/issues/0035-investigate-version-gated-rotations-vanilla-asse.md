# #0035 Investigate version-gated rotations, vanilla asset extraction and FIXED-only display transforms in Pack.

- 2026-12-14T17:17:27Z `issue`: Investigate version-gated rotations, vanilla asset extraction and FIXED-only display transforms in Pack.
- 2026-12-14T17:21:54Z `attempt`: Separated Builder mode and display selection from asset identity. Added coverage for all nine transform keys, handedness, parent sharing and synthetic download. :library:test with local client jars exited 0. (worked)
- 2026-12-14T17:24:50Z `fix`: 33 tests passed with 3 client jars. MCTest 26.4 loaded a4dbfe89feb79dee034e4a26c0b296db5a56f3e9. Left and FIXED head crops matched pixel for pixel in both views, with zero red mask difference for FREE. 1.21.11 and 26.2 compiled from local jars.
