# #0051 Composite migration breaks legacy selector, CMD and display assertions. Initial compile missing Locale import in Skins.

- 2026-12-15T06:06:09Z `issue`: Composite migration breaks legacy selector, CMD and display assertions. Initial compile missing Locale import in Skins.
- 2026-12-15T06:20:55Z `attempt`: Updated fixtures and verified original UV digest, overlapping slot selectors and removal, 35 tests and 12 motion scenes. Both steve trackers have 15 displays. (worked)
- 2026-12-15T06:25:37Z `fix`: Composite pack passed 35 Gradle tests with 1.21.4/26.3/26.4 clients and four consumer runs. MCTest 15 same-camera comparisons against local 1.0.0 were pixel-identical outside sky and animated glint.
