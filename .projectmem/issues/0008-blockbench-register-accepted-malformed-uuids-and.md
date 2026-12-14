# #0008 Blockbench register accepted malformed UUIDs, and extreme UV resolution values could escape as infinite scaled UVs. Enforce canonical UUIDs and bounded finite UV output.

- 2026-12-14T13:11:44Z `issue`: Blockbench register accepted malformed UUIDs, and extreme UV resolution values could escape as infinite scaled UVs. Enforce canonical UUIDs and bounded finite UV output.
- 2026-12-14T13:13:01Z `attempt`: Reproduced malformed ID acceptance in nestedRotationAndRelativePng. Added canonical UUID validation and minimum UV resolution of one. (worked)
- 2026-12-14T13:13:04Z `fix`: BlockbenchTest now passes the failing malformed UUID, extreme resolution and out-of-range cases. Offline clean test check build succeeded.
