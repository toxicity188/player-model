# #0031 Investigate BetterModel v3 sequential path allocation, shared naming, digest deduplication and client rendering.

- 2026-12-14T16:39:33Z `issue`: Investigate BetterModel v3 sequential path allocation, shared naming, digest deduplication and client rendering.
- 2026-12-14T16:44:53Z `attempt`: Implemented per-kind BetterModel order, explicit mapper overload and sorted equipment definitions. Existing :library:test with official client jars passed. (worked)
- 2026-12-14T16:51:26Z `attempt`: Direct BetterModel 3.8.0 Order method references matched all 2,887 built-in paths and bytes. Reserving a first in each shared allocator skipped all three occupied paths. (worked)
- 2026-12-14T16:52:31Z `fix`: Per-build BetterModel paths and typed naming pass 31 library and 1 plugin tests, Javadoc and both Java consumers. MCTest loaded both packs. ZIP 4,489,421 to 3,210,236 bytes with identical normalized content. See verification/REPORT.md for glint and three Aegis pixel differences.
