# #0049 Pre-release docs audit found PlayerModel.cape Javadoc @since 1.1.0 differs from project_version=1.0.0. Verify coverage of version tags against local artifact.

- 2026-12-14T22:46:58Z `issue`: Pre-release docs audit found PlayerModel.cape Javadoc @since 1.1.0 differs from project_version=1.0.0. Verify coverage of version tags against local artifact. [library/src/main/java/io/github/toxicity188/playermodel/PlayerModel.java:140]
- 2026-12-14T22:47:29Z `attempt`: Aligned cape Javadoc @since with initial 1.0.0 artifact and clarified the top-edge pivot. Only documentation changed. (partial)
- 2026-12-14T22:48:37Z `fix`: PlayerModel.cape Javadoc now reports Since 1.0.0 in regenerated HTML. Clean offline build with client fixtures, Javadoc and both Java 21 consumer modes passed.
