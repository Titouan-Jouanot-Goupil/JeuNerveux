# Milestones

Progress log for finishing JeuNerveux (army-taming action game inspired by Wild Tamer).
Each milestone is one commit; the version is in the commit message.

| # | Version | Milestone | Status |
|---|---------|-----------|--------|
| M0 | v1.2.0 | Setup: JDK (IntelliJ JBR 21), Gradle build, milestone log | Done |
| M1 | v1.3.0 | Optimized core rewrite + bug fixes | Planned |
| M2 | v1.4.0 | Combat AI, HUD, game over, pause | Planned |
| M3 | v1.5.0 | Leveling, army grows with level | Planned |
| M3b | v1.5.5 | Hero animals | Planned |
| M4 | v1.6.0 | Permanent progression (Spirit Essence, Shaman Camp) | Planned |
| M5 | v1.7.0 | Adventure world: zones and bosses | Planned |
| M6 | v1.8.0 | Elite animals and minimap | Planned |
| M7 | v1.9.0 | Abilities and potions | Planned |
| M8 | v1.10.0 | Endless Survival mode | Planned |
| M9 | v1.11.0 | Art pass | Planned |
| M10 | v2.0.0 | Balance pass and polish | Planned |

---

## M0 - Setup (v1.2.0)

- JDK: IntelliJ IDEA Community 2025.3 installed (winget). Its bundled JBR 21 is used to build:
  `JAVA_HOME="C:\Program Files\JetBrains\IntelliJ IDEA 2025.3\jbr"` then `gradlew build` / `gradlew run`.
- Gradle 9.0.0 is downloaded by the wrapper on first build.
- Added this file.
