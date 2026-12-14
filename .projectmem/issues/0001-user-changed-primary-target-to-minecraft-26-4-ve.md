# #0001 User changed primary target to Minecraft 26.4. Verify Paper build and BetterModel 3.8.0 compatibility, retaining baseline 1.21.4.

- 2026-12-14T12:40:28Z `issue`: User changed primary target to Minecraft 26.4. Verify Paper build and BetterModel 3.8.0 compatibility, retaining baseline 1.21.4.
- 2026-12-14T12:54:50Z `attempt`: Paper 26.4-67 starts PlayerModelTest. Local BetterModel 3.9.0 fails enabling because Cloud throws ClassNotFoundException for net.minecraft.commands.synchronization.ArgumentTypeInfos. (partial)
- 2026-12-14T12:59:22Z `attempt`: Paper 26.3 build 277 loaded BetterModel 3.8.0 and ViaVersion 5.13.0. MCTest 26.4 joined. BetterModel/build.zip generated after PlayerModelTest.onEnable. (worked)
- 2026-12-14T12:59:28Z `fix`: runServer now downloads pinned BetterModel 3.8.0 and ViaVersion 5.13.0. Paper reports V26_R3 and MCTest 26.4 in-world.
