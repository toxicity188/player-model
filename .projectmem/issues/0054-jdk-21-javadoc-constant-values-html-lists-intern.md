# #0054 JDK 21 Javadoc constant-values.html lists internal constants even when enclosing types use @hidden. Check field-level tags for CustomModelDataLayout, AssetReader and PackBuilder.

- 2026-12-17T07:19:44Z `issue`: JDK 21 Javadoc constant-values.html lists internal constants even when enclosing types use @hidden. Check field-level tags for CustomModelDataLayout, AssetReader and PackBuilder.
- 2026-12-17T07:22:05Z `attempt`: Added @hidden to public internal constant fields. Clean Javadoc no longer lists these fields in constant-values.html. (worked)
- 2026-12-17T07:22:08Z `fix`: Verified clean JDK 21 Javadoc without internal constants page or doclint warnings. Internal field descriptions remain in source.
