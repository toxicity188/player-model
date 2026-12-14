# Static client verification

Use a disposable local server. The gallery builds a platform and walls around (0,100,0), changes the test player's game mode, and binds the pack and skin server to 127.0.0.1:25585. Use the supplied server settings only on loopback. The client has no online credentials. Do not use production worlds or servers.

Install JDK 25 and 21, Node 24 and a graphics driver. Use the repository root as the working directory. The MCTest client is an independent Loom test harness. It is not included in the product build.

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
   For custom armor, compare `knight` with `knight_joint` from the front, side and back. Each scene must show 12 skin displays and 12 equipment displays. The bracers and boots follow the bent forearms and lower legs. Use `custom` to compare red and blue dye.
   Compare `knight` with `knight_control` (same red dye on the unmodified second asset). Then inspect `knight_jade`, `knight_gold` and `knight_redstone`. Only binding 0 changes. The red gem and bracers retain binding 1. Both trims use the same border and the shared vanilla palettes. The script resizes the window to 1280×720 before capture.
   For free rotations, compare `rotation_xyz` and `rotation_fixed` against `classic` from the front and side. The plugin compiles the same [crest](rotations.bbmodel) for 26.4 and 1.21.4 in separate namespaces. Both run on the 26.4 client. Compare silhouette and placement separately from face brightness.
7. Run `node verification/mctest/control.mjs quit` and type `stop` in the Paper console. Inspect server and client logs for model, texture, pack and command errors. Compare the recorded SHA-1 and number of successful loads for the entire selection sequence. Different BetterModel configuration or assets can change the combined hash.

The original 26.4 Paper experiment failed during BetterModel command registration. The pinned 26.3 server with ViaVersion is intentional. Do not open an existing 26.4 world on 26.3. The run task selects a separate `gallery263` world.
