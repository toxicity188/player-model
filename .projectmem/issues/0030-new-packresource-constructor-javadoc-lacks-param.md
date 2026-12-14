# #0030 New PackResource constructor Javadoc lacks params. IDEA found dangling ResourceKey Javadoc and missing @NotNull in stream ownership test.

- 2026-12-14T16:26:44Z `issue`: New PackResource constructor Javadoc lacks params. IDEA found dangling ResourceKey Javadoc and missing @NotNull in stream ownership test.
- 2026-12-14T16:27:07Z `attempt`: Reattached ResourceKey canonical Javadoc, documented internal resource construction and annotated the hostile OutputStream test parameter with testCompileOnly JetBrains annotations. (partial)
- 2026-12-14T16:29:01Z `fix`: Clean Javadoc and IDEA inspections on 17 Gradle module files passed. Only PackResource record suggestion remains. Retained class for array ownership and binary compatibility.
