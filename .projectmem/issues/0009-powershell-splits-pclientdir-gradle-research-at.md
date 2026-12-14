# #0009 PowerShell splits -PclientDir=.gradle/research at the dot. Gradle received empty clientDir. Quote property as a single argument.

- 2026-12-14T13:15:04Z `issue`: PowerShell splits -PclientDir=.gradle/research at the dot. Gradle received empty clientDir. Quote property as a single argument.
- 2026-12-14T13:15:34Z `attempt`: Quoted "-PclientDir=.gradle/research" via PowerShell. Clean build and optional official client test succeeded. (worked)
- 2026-12-14T13:15:37Z `fix`: Full Gradle build with quoted clientDir and --rerun-tasks executed all 20 tasks successfully.
