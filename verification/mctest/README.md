# Static client verification

Use a disposable local server. The gallery builds a platform and walls around (0,100,0), changes the test player's game mode, and binds the pack and skin server to 127.0.0.1:25585. Use the supplied server settings only on loopback. The client has no online credentials. Do not use production worlds or servers.

Install JDK 25 and 21, Node 24 and a graphics driver. Use the repository root as the working directory. The MCTest client is an independent Loom test harness. It is not included in the product build.

The default client is 26.4. For the native 26.3 check set `$env:PLAYERMODEL_CLIENT='26.3'` in each shell before starting the server, client and control script. This selects the matching client JAR, Fabric API, MCTest and pack format. Paper stays on 26.3. To check short paths set `$env:PLAYERMODEL_OBFUSCATE='true'` in the server shell. Run `node verification/mctest/control.mjs connect key=f1 paths` on a fresh client for the ten static comparison scenes. Save the screenshots before changing profiles.

1. Prepare the test directories in PowerShell on a fresh checkout. Preserve existing configurations if reusing a workspace.

```powershell
New-Item -ItemType Directory -Force test-plugin/run,verification/mctest/run
Copy-Item verification/mctest/server.properties test-plugin/run/
Copy-Item verification/mctest/options.txt verification/mctest/run/
npm.cmd ci --prefix verification/mctest --ignore-scripts
```

2. Run `./gradlew.bat :test-plugin:runServer --no-configuration-cache`. Review the [Minecraft EULA](https://aka.ms/MinecraftEULA) yourself. If you accept it, set the value in the generated `test-plugin/run/eula.txt` yourself and restart. Never commit that file. The task installs the shaded plugin, BetterModel 3.8.0 and ViaVersion 5.13.0. The test plugin loads a local `test-plugin/run/plugins/PlayerModelTest/26.4.jar` or downloads the official 26.4 client during startup. Wait for BetterModel to create `plugins/BetterModel/build.zip` under the run directory. Leave its default namespace and zip output enabled.
3. In the server console run `whitelist add ModelTester`. The server listens on 127.0.0.1:25584. No operator permission is needed.
4. In another terminal run `./gradlew.bat -p verification/mctest runClient`. Wait for `node verification/mctest/control.mjs status` to report the 26.4 title screen. The client uses port 25612, 1280×720 and GUI scale 2. MCTest Fabric 26.4.0.1 runs only here. See the [MCTest documentation](https://mctest.coolerpromc.com/).
5. From a fresh client run `node verification/mctest/control.mjs connect key=f1 capture`. If the HUD is already hidden, omit `key=f1`. The script requests the pack, accepts the gallery prompt, checks the server's successful-load event and waits for the client overlay to disappear. Keep the client running until the script clears the displays. Inspect the previews in `artifacts/` and original PNGs under `run/mctest/screenshots/`. Copy reviewed evidence to `verification/evidence/`. The script does not overwrite reviewed evidence.
6. To inspect one pose, run `node verification/mctest/control.mjs joint "camera side" wait=700 shot=joint-side`. The equivalent game commands are `/playermodeltest pose joint`, `/playermodeltest camera side`, `/playermodeltest clear`. Start a session with `/playermodeltest pack`, then `/playermodeltest gallery`. The scenario list in control.mjs includes the native mannequin and BetterModel comparisons. Use a single figure for side captures to avoid occlusion.
   Use `gallery` for the three suits, `skins` for Blockbench Wide and Slim alongside Steve and Alex, and `overlays` for Steve with and without outer layers. The local client JAR supplies the two natural skins.
   Use `rpg_slim`, `rpg_dusk`, `rpg_dye` or `rpg_trim` to compare all three sets in one shot. Use `aegis_slim_stride`, `ranger_slim_stride` or `arcanist_slim_stride` to check Alex in motion.

   Select `aegis`, `ranger` or `arcanist`. Append `_joint`, `_slim`, `_slots`, `_dusk`, `_default`, `_dye`, `_trim` or `_glint`. Slots appear in head, chest, legs and feet order. Compare the default view before and after dusk. Binding 1 retains its original artwork. Glint covers the whole item at each joint occupied by the chest slot.
   Append `_twist`, `_salute`, `_stride` or `_roll` for looping BetterModel playback. For example, run `/playermodeltest pose ranger_twist` and `/playermodeltest camera angle`. Use `motion` or `rpg-capture` in place of `capture` for motion only or the complete RPG subset. The script checks rotation changes on all 12 original bones and the presence of their displays over 90 ticks per scene, and saves nine frames per animation. It resizes the window to 1280×720 before capture.
   Run `node verification/mctest/control.mjs connect key=f1 rotations` on a fresh client for the six rotation screenshots. The plugin compiles the same [crest](rotations.bbmodel) in two namespaces. Compare LEGACY in FIXED (`rotation_fixed`) and third-person left hand (`rotation_left`) with FREE (`rotation_xyz`) from the front and side. Compare silhouette and placement separately from face brightness.
7. Run `node verification/mctest/control.mjs quit` and type `stop` in the Paper console. Inspect server and client logs for model, texture, pack and command errors. Compare the recorded SHA-1 and number of successful loads for the entire selection sequence. Different BetterModel configuration or assets can change the combined hash.

The original 26.4 Paper experiment failed during BetterModel command registration. The run task selects the latest Paper 26.3 build and uses ViaVersion for the 26.4 client. Do not open an existing 26.4 world on 26.3. The run task selects a separate `gallery263` world.

## BetterModel integration

Use the same isolated server and client as above. Keep BetterModel's default `steve` rig and the generated PlayerModel examples. Run `node verification/mctest/control.mjs connect key=f1 integration` from a fresh client or `node verification/mctest/control.mjs integration` when already connected with the HUD hidden.

The scenario checks 16 display UUIDs on pm_player and 15 on pm_steve, compares the latter with BetterModel steve, then verifies zero after removal. It tests the 13 stock tags, overlapping shin layers, native head items, all four glint slots and reload recovery. Leave player-assets/models/steve.bbmodel, player-assets/assets/pmprobe/ and player-assets/capes/pmprobe.png unused. A name conflict and malformed input deliberately produce warnings. The scenario removes its fixtures and reloads the original pack.

Run `java verification/CapeComparison.java` from the repository root after integration. It compares three 1280×720 PNG pairs at the fixed camera, checks the cape edge with and without chest armor, tests flutter and removal, and compares separate bands for each slot against pm-plain. Leggings glint also affects the boots on the shared shin item. Inspect pm-pumpkin, pm-skull, pm-elytra, pm-combination and pm-reloaded manually. The reference dummy uses the original SkinData.cape implementation with the visibility gate bypassed because ProfiledDummy does not implement Profiled.

Use `node verification/mctest/control.mjs pm=spawn "pm=equip chest leather" "pm=dye chest #FF3761" pm=info displays pm=remove` to inspect individual steps after pack acceptance. See the [command reference](../gallery.md#bettermodel-직접-테스트).

## Compare the two pack layouts

Use the same client, camera and hidden HUD for both runs. Keep the original PNG files under `run/mctest/screenshots/`. Run `capture` on the composite server. Run the following with the matching local 1.0.0 server plugin and its original player rig, using the current control script. Use an isolated server directory for each version so the installed rigs do not conflict.

```sh
node verification/mctest/control.mjs paths red wait=800 shot=paths-red blue wait=800 shot=paths-blue empty wait=800 shot=paths-empty rpg wait=800 shot=paths-rpg joint wait=800 shot=paths-joint clear
java verification/CapeComparison.java limbs
```

The check compares 15 pairs at 1280×720. It excludes sky and the rightmost animated glint sample in the trim scene. The separate integration run checks glint on the whole shin item when either leggings or boots request it.
