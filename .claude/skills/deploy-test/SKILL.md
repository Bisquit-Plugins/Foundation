---
name: deploy-test
description: Build the Foundation mod jar with the Gradle build cache and swap it into the "Foundation Tests" Modrinth instance, optionally restarting the running game. Use for "deploy", "swap the jar", "update the test instance", "rerun" or "rebuild and relaunch" in this project
---

# Deploy to Foundation Tests

The "Foundation Tests" instance is the Modrinth App profile folder
`~/Library/Application Support/ModrinthApp/profiles/NeoForge 1.21.1` (another profile, "Fabulously Optimized (10)",
shares the display name but is Fabric, never touch it). The mod lives there as `mods/foundation-<version>.jar`

## Run

```sh
.claude/skills/deploy-test/scripts/deploy.sh             # build and swap
.claude/skills/deploy-test/scripts/deploy.sh --relaunch  # also stop and restart a running game
```

Run it from the repo root with a timeout of 10 minutes. What it does:

1. Builds through `tools/gradle.sh jar --build-cache` with `JAVA_HOME_21` set to the local JBR 21, so build slots are
   shared with other agents and task outputs come from the local build cache (`org.gradle.caching=true` is also in
   `gradle.properties`). The `build` folder is a symlink outside the project, so nothing lands in the project folder
2. Deletes any other `foundation-*.jar` in the profile's `mods`, then replaces `foundation-<version>.jar` atomically
3. Deletes the built jar from `build/libs`, so no leftover jar remains
4. With `--relaunch`: reads the running game's argv, stops it gracefully (it saves the world), swaps the jar and starts
   the same command again without Modrinth's `theseus` wrapper, which only works when launched from the app. Output goes
   to `logs/relaunch.log` in the profile. The saved argv holds an access token and is deleted right after use

Without `--relaunch`, a running game keeps the old classes, so the script warns and the user needs to restart it

## Report

- Build failure: show the relevant compiler or Gradle errors, do not swap anything
- Success: say the jar was swapped, its size, and whether the game was relaunched or still needs a restart
- Do not commit or push as part of this skill
