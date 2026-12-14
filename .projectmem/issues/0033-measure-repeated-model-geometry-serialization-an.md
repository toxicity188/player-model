# #0033 Measure repeated model geometry serialization and validate parent inheritance for static equipment, trims and skin pixel models.

- 2026-12-14T16:53:19Z `issue`: Measure repeated model geometry serialization and validate parent inheritance for static equipment, trims and skin pixel models.
- 2026-12-14T16:59:02Z `attempt`: Deferred equipment material references, factored shared batches including filtered trim faces, reused opaque pixels, and reconstructed original flat SHA-256 pack fixtures. :library:test passed for all three official client jars. (worked)
- 2026-12-14T17:12:21Z `fix`: Equipment parents and opaque skin inheritance passed 32 tests, flat fingerprints on 1.21.4/26.3/26.4, both consumers and external Order. Mixed geometry serializations 3028 to 882, ZIP -13.13%, median build +0.34%. MCTest 26.3/26.4 each matched 9 of 10 scenes below sky, differences confined to glint. See verification/REPORT.md.
