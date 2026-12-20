# Development

[← SD_SMP features and server setup](README.md) · [Build and test](#build-and-test) · [Coordinates](#coordinate-storage-and-lookup) · [Upgrades](#upgrading-from-v11) · [Migrations](#adding-a-config-migration) · [Playtesting](#playtest-checklist)

## Build and test

Use Maven and JDK 17 or newer. Run these commands from the repository root.

```sh
mvn --version
mvn verify
```

Check the Java version in the first command's output. The [Maven build](pom.xml) targets Java 17 and compiles against the Spigot 1.18 API. The server supplies that API at runtime. Multiverse-Core is optional.

Maven writes `target/SD_SMP-2.0.0.jar` for version 2.0.0. Change the project version in `pom.xml` for a release. Maven fills in `${project.version}` in [plugin.yml](src/main/resources/plugin.yml) during the build. The YAML templates keep their literal text.

Use `mvn test` for the full test suite or run one class while working on a feature.

| Command | Coverage |
| --- | --- |
| `mvn -Dtest=CoordsTest test` | [Coordinate tests](src/test/java/ca/sirdanieliii/SD_SMP/coords/CoordsTest.java) cover world selection, chat actions, tracking and teleport history. |
| `mvn -Dtest=ConfigMigrationTest test` | [Migration tests](src/test/java/ca/sirdanieliii/SD_SMP/configuration/ConfigMigrationTest.java) exercise upgrades, backups, missing defaults and recovery from invalid files. |
| `mvn -Dtest=GameplayTest test` | [Gameplay tests](src/test/java/ca/sirdanieliii/SD_SMP/events/GameplayTest.java) cover commands, permissions, signs, scoreboards and the wand. |

The tests use JUnit and Mockito. Migration tests work on copies of the [v1.1 fixtures](For%20Testing/From%20v1.1). Keep the originals unchanged. For a clean build, `mvn clean verify` removes the entire `target/` directory first. Keep any JARs you want to archive elsewhere. Git ignores `releases/`.

## Where to make changes

| Area | Start here |
| --- | --- |
| Plugin lifecycle | [SD_SMP.java](src/main/java/ca/sirdanieliii/SD_SMP/SD_SMP.java) loads settings, registers commands and listeners, and stops tasks on shutdown. |
| Commands and permissions | [plugin.yml](src/main/resources/plugin.yml) declares top-level commands and permission defaults. [CommandManager](src/main/java/ca/sirdanieliii/SD_SMP/commands/CommandManager.java) routes grouped commands to [subcommands](src/main/java/ca/sirdanieliii/SD_SMP/commands/subcommands). |
| Chat output | [ChatPaginator](src/main/java/ca/sirdanieliii/SD_SMP/utilities/ChatPaginator.java) renders the requested page. [Utilities](src/main/java/ca/sirdanieliii/SD_SMP/utilities/Utilities.java) handles colour codes, text replacements and YAML key validation. |
| Gameplay | [Events](src/main/java/ca/sirdanieliii/SD_SMP/events/Events.java) handles player and world events. [Scoreboards](src/main/java/ca/sirdanieliii/SD_SMP/events/Scoreboards.java) owns the `sd_smp_health` objective. [ItemManager](src/main/java/ca/sirdanieliii/SD_SMP/items/ItemManager.java) defines the wand. |
| Configuration | [ConfigManager](src/main/java/ca/sirdanieliii/SD_SMP/configuration/ConfigManager.java) applies settings and updates online player files. [ConfigYML](src/main/java/ca/sirdanieliii/SD_SMP/configuration/ConfigYML.java) handles file updates for the [config classes](src/main/java/ca/sirdanieliii/SD_SMP/configuration/configs). |

## Coordinate storage and lookup

Each player has a file at `plugins/SD_SMP/playerdata/<player-uuid>.yml`. The [player template](src/main/resources/default_player_config.yml) defines the initial fields. Once a save exists, the coordinate section looks like this.

```yaml
coordinates:
  90c74935-2b59-4839-a4ca-69ef8bffb219:
    world_name: Survival
    dimension: overworld
    coords:
      base:
        x: 128
        y: 64
        z: -32
```

[Coord](src/main/java/ca/sirdanieliii/SD_SMP/coords/Coord.java) writes integer block coordinates under the world's UUID. A replacement world can reuse the original name, so resolve saves by UUID. Saves for unloaded worlds stay on disk and reappear when the same UUID loads again.

[CoordsUtility](src/main/java/ca/sirdanieliii/SD_SMP/coords/CoordsUtility.java) handles lookups for commands and Tab completion.

- **Main worlds.** Read `level-name` from `server.properties`. The Nether and End use the `_nether` and `_the_end` suffixes. If the property is unavailable, fall back to the first loaded normal world. An explicit world must match the requested dimension.
- **Name lookup.** Resolve the requested name directly inside each matching loaded world. Keep its original case and punctuation. Bukkit treats `.` as a path separator and `==` as a serialization marker. The [set command](src/main/java/ca/sirdanieliii/SD_SMP/commands/subcommands/coords/coordsSet.java) also rejects whitespace and reserved command names.
- **Ordering.** Sort the results alphabetically in memory before pagination. Identical names put the current world first. Listing and tab completion leave YAML order intact.
- **World arguments.** Accept world names case-insensitively. Use `worldArgument` to emit a UUID for names that would be ambiguous in a command, such as numeric names or names containing spaces.

### Session state

[PlayerCache](src/main/java/ca/sirdanieliii/SD_SMP/PlayerCache.java) keys online sessions by player UUID. Access it on the server thread. Logout removes the player's entry and stops tracking. Plugin shutdown clears all sessions. Player YAML files remain separate from this cache.

| Component | Behaviour to preserve |
| --- | --- |
| [CoordActions](src/main/java/ca/sirdanieliii/SD_SMP/coords/CoordActions.java) | Keeps up to 256 personal list links and one pending deletion. A new prompt replaces the previous one. Confirm and Cancel consume the prompt once. Recheck permission, world, name and position before deleting. Invalidate links after a successful overwrite or clear. |
| [CoordTracker](src/main/java/ca/sirdanieliii/SD_SMP/coords/CoordTracker.java) | Tracks a snapshot of the destination. A different target replaces the current one. Arrival uses 3D distance. World changes and loss of permission stop the trail. |
| [TeleportHistory](src/main/java/ca/sirdanieliii/SD_SMP/coords/TeleportHistory.java) | Keeps up to 100 positions in travel order and 256 personal coordinate links. Record only successful coordinate teleports. Include the departure point if the player walked between trips. A new trip clears forward history. |

The history menu displays the newest entries first. Its arrow marks the current visit. The server may adjust the landing height if a block is occupied. A failed or cancelled teleport must leave the history cursor unchanged.

The server setting `coords_tracking_radius` applies to active trails on `/smp reload`. Missing, nonpositive or nonfinite values fall back to 3 blocks. The target stays at the position captured when tracking started.

## Upgrading from v1.1

Back up `plugins/SD_SMP/` before installing the new JAR. The plugin updates server files on startup or `/smp reload`. It updates player files on join and for online players during a reload.

- **Backups.** A version upgrade copies the original file to `config-old.yml`, `<uuid>-old.yml` or the equivalent for that file. Further backups use `-old-2.yml`, `-old-3.yml` and so on.
- **Settings and messages.** Legacy MOTD and welcome strings switch to `&` colour codes. Custom lists move to [messages.yml](src/main/resources/messages.yml). Existing lists there take precedence. Empty lists use bundled messages at runtime.
- **Statistics.** Bukkit supplies the lifetime death total, even after a reset. The saved PvP count is capped at that total. Remaining deaths count as non-player deaths.
- **Locations.** [ConfigPlayer](src/main/java/ca/sirdanieliii/SD_SMP/configuration/configs/ConfigPlayer.java) migrates each available dimension independently. A missing main world leaves its legacy entries in place for a later join or reload. Exact name collisions use the next free suffix starting at `_2` and log the rename.
- **Legacy names.** Use the buttons in `/coords list all` for saves with spaces or reserved names. Share uses a personal link for these entries. Reopen the list if the link expires.

If a player file fails to load, `/smp reload` reports the count and logs the affected paths. Other players' files still load. If a server configuration fails during reload, the previous settings stay active. Correct the file and retry the reload.

## Adding a config migration

The server settings, messages, errors and player files each have their own `config-version`. The plugin release number is separate.

**For a new setting**, add the default to the relevant [resource template](src/main/resources) and read it in `ConfigManager`. The next update fills missing keys recursively, preserving explicit values such as `false`, `0` and empty strings. A new default alone needs no version bump.

**For a rename or format change**, increment that file's `config-version` by one. Keep each earlier case in its subclass. For example, a future rename of `welcome.stay` to `welcome.duration` in [config.yml](src/main/resources/config.yml) would add this case before `default` in [ConfigMain.migrate](src/main/java/ca/sirdanieliii/SD_SMP/configuration/configs/ConfigMain.java).

```java
case 2 -> move("welcome.stay", "welcome.duration");
```

Update the reader and add a regression test for both the upgrade and a second reload. Check what happens when the destination key already exists. `move` preserves its value.

### How an update runs

1. `ConfigYML.update()` reads the template version and runs each migration step in order. A missing step or unsupported newer version stops the update for that file.
2. `normalize` runs on every update, including files already at the current version. Use it for repeatable repairs such as retrying a missing world.
3. The updater fills missing defaults and skips unchanged files. Keep individual migration steps in memory so the updater can write the complete result once.
4. The writer creates a temporary file in the destination directory, backs up the original on a version upgrade and replaces it atomically. Rewriting YAML can remove inline comments.

## Playtest checklist

Use a disposable server with two players. Add a second overworld with Multiverse-Core for the multi-world checks.

- [ ] Check the plugin version on startup, run `/smp` and verify that a regular player can save a location but needs permission to teleport.
- [ ] Save `base` in two worlds. Compare `/coords list base`, `/coords list all overworld` and `/coords list all overworld --SHOWALL`. Check the current world appears first for matching names.
- [ ] Use Track, Share and Delete on a later page. Check private particles, the action bar, recipient completion and the exact world in the deletion prompt. Try cancelling, waiting 61 seconds and overwriting a save before confirming.
- [ ] Click a position, go back and forward, then disconnect. Confirm that saves persist and session links expire.
- [ ] Upgrade a copy of a v1.1 player file, reload twice and restart. Verify backups, punctuation, statistics and coordinates in each world.
- [ ] Check signs, health displays alongside another objective, PvP statistics, portal and equipment rules, both Ivan commands and the wand with and without permission.

The [2.0.0-ALPHA-03 regression report](SD_SMP-test-report.md) records earlier findings and test methods. Use the checklist above for the current coordinate features.
