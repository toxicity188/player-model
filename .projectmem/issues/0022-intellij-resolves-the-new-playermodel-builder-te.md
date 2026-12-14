# #0022 IntelliJ resolves the new PlayerModel.Builder.texture Javadoc link to the private EquipmentData.Builder.texture field. Qualify the method signature.

- 2026-12-14T15:08:08Z `issue`: IntelliJ resolves the new PlayerModel.Builder.texture Javadoc link to the private EquipmentData.Builder.texture field. Qualify the method signature. [library/src/main/java/io/github/toxicity188/playermodel/PlayerModel.java:268]
- 2026-12-14T15:08:19Z `attempt`: Qualified the texture and trim builder method signatures in Javadoc. IDEA now reports zero problems in PlayerModel.java. (worked)
- 2026-12-14T15:08:22Z `fix`: IDEA get_file_problems returned an empty list after adding explicit method parameters to both Javadoc links.
