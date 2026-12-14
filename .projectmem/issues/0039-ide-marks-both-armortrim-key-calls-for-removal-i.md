# #0039 IDE marks both ArmorTrim key() calls for removal in Paper. Use registry lookup. Clean new nullability warnings.

- 2026-12-14T21:20:37Z `issue`: IDE marks both ArmorTrim key() calls for removal in Paper. Use registry lookup. Clean new nullability warnings. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerState.java:58]
- 2026-12-14T21:21:15Z `attempt`: Switched to Registry.getKeyOrThrow and fixed nullable tags, BasicCommand arrays and ItemStack checks. IDEA flags Bukkit Registry fields deprecated. (partial)
- 2026-12-14T21:21:24Z `attempt`: Read trim pattern and material through RegistryAccess.registryAccess().getRegistry(RegistryKey...).getKeyOrThrow. (worked)
- 2026-12-14T21:21:26Z `fix`: IntelliJ get_file_problems returns no findings on all six integration classes.
