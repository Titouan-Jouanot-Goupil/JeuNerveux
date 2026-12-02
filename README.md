# JeuNerveux

A top-down action game inspired by Wild Tamer: you play a shaman who tames every animal you defeat, grows an army
and heroes, and fights through four zones up to the Great Bear. Two modes: **Adventure** (one map, zone bosses,
final boss) and **Endless Survival** (scaling waves, high score), with permanent upgrades between runs.

## Technologies

| Category | Technology |
|---|---|
| Language | Java 21 |
| Graphics / input | Java AWT (Canvas + BufferStrategy), no external library |
| Build | Gradle 9 (wrapper included) |
| JDK | Any JDK 21 or newer (tested: IntelliJ JBR 21, Temurin 24) |

## How to run

### Dev

A JDK 21 or newer is required. In IntelliJ: open the project, pick a JDK 21+ as Project SDK and Gradle JVM, then run the Gradle task `application > run`. From a terminal (Windows, PowerShell), for example with IntelliJ's JBR:

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.3\jbr"
```

```powershell
.\gradlew.bat run
```

Map editor tools on the title screen: `.\gradlew.bat run -Djn.editor=true`

### Prod

```powershell
.\gradlew.bat jar
```

```powershell
java -jar build\libs\JeuNerveux-2.1.0.jar
```

A pre-built `JeuNerveux-2.1.0.jar` is also at the root of the repository.

### Test

No unit test suite yet. The balance simulator and the scripted autopilot are used as checks (see README-LARGE.md).

Full documentation: [README-LARGE.md](README-LARGE.md). Development log: [MILESTONES.md](MILESTONES.md).
