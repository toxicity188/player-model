# #0029 PlayerModel API integration: trace BetterModel managers, Gson and selector/CMD paths, vanilla extraction and offline cache ownership.

- 2026-12-14T16:20:34Z `issue`: PlayerModel API integration: trace BetterModel managers, Gson and selector/CMD paths, vanilla extraction and offline cache ownership.
- 2026-12-14T16:25:18Z `attempt`: Added builder Gson, HttpClient metadata download, namespace policy, extraction stage and immutable queries. :library:test with all three client JARs passed, including explicit-prefix hashes. New contract checks pending. (partial)
- 2026-12-14T16:33:15Z `attempt`: Final checks passed for namespace normalization across every official JSON and PNG, offline extraction failure and cache repair, injected Gson, both Java 21 consumer forms and MCTest. No renderer edits. (worked)
- 2026-12-14T16:33:19Z `fix`: 30 tests, Javadoc and both Java 21 consumers passed. MCTest Fabric 26.4 loaded bc0f5d3ff16a4358a14f1e159ae6deade8cb8834 once across 64 scenes and 198 PNGs. See verification/REPORT.md.
