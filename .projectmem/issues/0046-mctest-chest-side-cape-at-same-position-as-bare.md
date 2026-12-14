# #0046 MCTest chest-side cape at same position as bare-side until flutter starts. Check idle transformation dirtiness after itemMapping.

- 2026-12-14T22:15:39Z `issue`: MCTest chest-side cape at same position as bare-side until flutter starts. Check idle transformation dirtiness after itemMapping. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerTag.java]
- 2026-12-14T22:17:49Z `attempt`: Use the cape pivot and an offset child for 3.8.0, switch only their items. Initialize wing and native head scales on air. (partial)
- 2026-12-14T22:18:31Z `fix`: Static extra child at cape pivot +1 Blockbench Z. MCTest cape-armored.png moves outward while idle, cape-flutter.png follows the animated pivot.
