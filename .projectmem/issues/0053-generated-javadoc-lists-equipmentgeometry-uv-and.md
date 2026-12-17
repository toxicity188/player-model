# #0053 Generated Javadoc lists EquipmentGeometry.UV and EquipmentGeometry.Batch despite the enclosing type being @hidden and @ApiStatus.Internal. The guide and BetterModel exclude both.

- 2026-12-17T06:39:21Z `issue`: Generated Javadoc lists EquipmentGeometry.UV and EquipmentGeometry.Batch despite the enclosing type being @hidden and @ApiStatus.Internal. The guide and BetterModel exclude both. [library/src/main/java/io/github/toxicity188/playermodel/equipment/EquipmentGeometry.java:34]
- 2026-12-17T06:40:10Z `attempt`: Added @hidden to both nested records, following CustomModelDataLayout.SlotLayout. Regenerated Javadoc lists exactly 16 public types. (worked)
- 2026-12-17T06:40:14Z `fix`: Clean Javadoc now exposes only the 14 guide types and two builders. All 13 documentation examples compile to identical class files against Central 2.0.0 and the renamed build.
