# #0045 Legacy steve DummyTracker renders the supplied skin without cape in old-back.png. Check Profiled.skinParts and ModelProfileSkin.

- 2026-12-14T22:14:50Z `issue`: Legacy steve DummyTracker renders the supplied skin without cape in old-back.png. Check Profiled.skinParts and ModelProfileSkin. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/Reference.java]
- 2026-12-14T22:17:35Z `attempt`: Bind only cape_cape on the reference dummy to the original context.skin().cape(PlayerArmor.EMPTY), bypassing the unavailable Profiled gate. (partial)
- 2026-12-14T22:18:24Z `fix`: Reference.show uses stock SkinData.cape on the ProfiledDummy. MCTest legacy-back.png now shows the asymmetric cape.
