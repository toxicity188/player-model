# #0010 IDEA reports Java files outside content roots during baseline inspection. Verify linked Gradle modules and inspection project path.

- 2026-12-14T13:29:24Z `issue`: IDEA reports Java files outside content roots during baseline inspection. Verify linked Gradle modules and inspection project path.
- 2026-12-14T13:30:56Z `attempt`: Synced the linked Gradle project. IDEA MCP now lists library and test-plugin source sets. (worked)
- 2026-12-14T13:31:14Z `fix`: IDEA get_file_problems completed on all 28 Gradle project Java/Kotlin DSL files after sync. Standalone verification fixtures remain outside module roots.
