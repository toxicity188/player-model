# #0040 BetterModel 3.8.0 BetterModelEventBusImpl.BusManager.invoke removes throwing listeners. Duplicate ModelAssetsEvent IDs must not escape handler or break later reloads.

- 2026-12-14T21:26:20Z `issue`: BetterModel 3.8.0 BetterModelEventBusImpl.BusManager.invoke removes throwing listeners. Duplicate ModelAssetsEvent IDs must not escape handler or break later reloads. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PackBridge.java]
- 2026-12-14T21:26:35Z `attempt`: Preflight all model IDs against PLAYER event, retain failure in per-reload state and check at verification. No listener exception. (partial)
- 2026-12-14T21:28:24Z `fix`: MCTest saw Duplicate BetterModel player steve, then PMTest submitted [pm_player] and verified two later reloads on the same server.
