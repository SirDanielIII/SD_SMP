# SD_SMP regression retest

19 December 2026 · Toronto · 2.0.0-ALPHA-03

**All 13 findings addressed.** The rebuilt JAR passed all 299 previous Paper 26.3 checks and three additional cases. All 14 earlier failures now pass. Minecraft 1.18 and Java 17 are the new minimums. The old 1.16.5 startup blocker was resolved by retiring that target.

Use SD_SMP-2.0.0-ALPHA-03.jar from target. The version label is unchanged, so check its SHA-256 before deployment. Keep a backup of player files and scoreboard data.

**Rebuilt SHA-256**

`5c93d545ffffd9e51b7c56d3f4364c2d82defc5cd2cb5ccce0840246062c786b`

[Review the searchable results and before-and-after evidence](SD_SMP-test-report.html)

## Test results

| Server or build | Runtime | Passed | Scope |
| --- | --- | --- | --- |
| Paper 1.18 build 66 | Java 17.0.12 | 29 / 29 | Standard startup, two protocol clients, command and teleport checks, plus a second server session for inventory, permissions and scoreboard checks. |
| Paper 26.3 build 277 | Java 25.0.5.0.2 | 302 / 302 | Supplied server copy with the full command and event suite, a restart and a separate Multiverse-Core 5.8.3 instance. |
| Maven | Java 17.0.12 | 30 / 30 | 12 migration tests, 11 coordinate tests, 7 new gameplay and reload tests. No failures, errors or skips. |

## JAR comparison

| Artifact | Enable | Coords | Online reload | Kill credit | Non-PvP | Other score | Console wand |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Rebuilt ALPHA-03 | Pass | Pass | Pass | Attacker | Correct | 37 kept | Handled |
| Previous ALPHA-03¹ | Pass | Pass | Pass | Victim | Late | Removed | Exception |
| Original ALPHA-03 | Pass | Failed | Pass | Victim | Late | Removed | Exception |
| Shaded ALPHA-03 | Pass | Failed | Pass | Victim | Late | Removed | Exception |
| ALPHA-02 | Pass | Unavailable | Exception | Victim | Correct | 37 kept* | Exception |

¹ Previous ALPHA-03 is the pre-fix result saved in the original report. The four JARs in target were run individually during this review. The comparison builds received the shared two-player sequence. The old original and shaded artifacts still failed coordinate retrieval. ALPHA-02 lacked the coordinate command and its reload threw ConcurrentModificationException, which limits interpretation of its retained score (*).

## Resolution of the 13 findings

### F01 · Minecraft and Java minimum

**Support changed** · pom.xml, dependency-reduced-pom.xml, plugin.yml and README.md

- **Before** — Paper 1.16.5 build 794 could not load the Java 17 JAR under its supported JVM settings.
- **Change** — The minimum is now Minecraft 1.18 and Java 17. Both Maven descriptors target the 1.18 Spigot API. The bundled plugin.yml declares 1.18.
- **Retest** — Paper 1.18 build 66 started on Java 17.0.12 with no override. Two clients used the rebuilt JAR. All 36 plugin classes target Java 17.
- **Repeat** — Start the current JAR on Paper 1.18 build 66 using Java 17 with default JVM compatibility checks. Confirm SD_SMP enables and accepts a player connection.

### F02 · Unrelated scoreboard data

**Fixed** · events/Scoreboards.java

- **Before** — The score for an unrelated objective changed from 37 to unset when the player left.
- **Change** — On disconnect, rebuild only the SD_SMP health objective on affected boards. The Spigot 1.18 board-wide reset would remove other plugins’ scores.
- **Retest** — The same score stayed at 37 across disconnect on both Paper versions. The separate enabled and disabled controls also passed on 26.3.
- **Repeat** — Keep a second viewer online. Create an objective with /scoreboard objectives add control dummy, then run /scoreboard players set QaCtrl control 37. Disconnect QaCtrl and query /scoreboard players get QaCtrl control. Repeat with health_under_name.enabled off.

### F03 · PvP kill attribution

**Fixed** · events/Events.java

- **Before** — The victim received the kill.
- **Change** — Credit the attacker’s own player file. Update PvP deaths in the victim’s file and exclude self-kills from kill credit.
- **Retest** — After one PvP kill, QaHawk had 1 kill and QaLeaf had 0 kills and 1 PvP death. Reload preserved the counts.
- **Repeat** — With two fresh players in the same world, run /damage QaLeaf 100 minecraft:player_attack by QaHawk. Respawn QaLeaf. Compare /death kills, /death player and both player files.

### F04 · Wand permissions after grant

**Fixed** · events/Events.java

- **Before** — A de-opped holder could launch a fireball.
- **Change** — Recheck sd_smp.god.wand for item powers and cancel unauthorized melee damage with the wand.
- **Retest** — With permission revoked, the held wand produced 0 fireballs, 0 strikes and 0 explosions on both versions. A cow stayed at 10 health. An authorized hit on 26.3 reduced 10 to 0.
- **Repeat** — Give an operator the wand, remove operator status, verify the permission is false, then trigger a main-hand right click in air. The probe counted one new fireball.

### F05 · Death counts before reload

**Fixed** · events/Events.java and configuration/configs/ConfigPlayer.java

- **Before** — The saved total and non-player count lagged by one death.
- **Change** — Reopen the latest player file on the next server tick, after Bukkit updates the death statistic. Reconcile both death paths against that value.
- **Retest** — After PvP and /kill, the total was 2 with 1 PvP and 1 non-player death before reload. All three stayed correct afterward.
- **Repeat** — Repeat the PvP test. Respawn, run /kill on the victim and respawn again. Check both commands before and after /smp reload.

### F06 · K/D at exactly 0.50

**Fixed** · commands/subcommands/death/deathKDR.java

- **Before** — The command gave no response for 1 kill and 2 PvP deaths.
- **Change** — Include 0.50 in the middle display range.
- **Retest** — The five inputs 1/3, 1/2, 2/3, 1/1 and 3/0 returned 0.33, 0.50, 0.67, 1.00 and 3.00.
- **Repeat** — Set kills to 1 and death_by_player to 2 in a disposable online player file, then run /death kdr before a reload. Compare with 1 and 3.

### F07 · Console wand handling

**Fixed** · commands/Wand.java

- **Before** — The console sender was cast to Player and threw ClassCastException.
- **Change** — Check the sender before processing the command.
- **Retest** — The console received the player-only response on both versions. No command exception occurred in either current run.
- **Repeat** — Run wand at the server console. Paper logged a command exception at Wand.java line 31.

### F08 · Partial configuration reloads

**Fixed** · configuration/ConfigManager.java and commands/SMP.java

- **Before** — An invalid player file was logged while the command reported complete success.
- **Change** — Count player update failures and notify the operator after applying valid settings. Continue updating the other online players.
- **Retest** — Malformed YAML and version 999 each produced a one-player warning. Both files stayed unchanged. Restoring valid YAML produced a full success message in each case.
- **Repeat** — While a disposable player is online, replace their copied YAML with a malformed sequence or config-version 999. Reload as another operator, compare chat with the log and try saving a coordinate. Restore the original and reload.

### F09 · Stale health on other viewers’ boards

**Fixed** · events/Scoreboards.java

- **Before** — A separate viewer retained the departing player’s health entry.
- **Change** — Track the boards used by the plugin without retaining discarded boards. Repopulate active boards with the remaining players.
- **Retest** — QaMate was present before quit and absent afterward. The unrelated sidebar stayed at 7 on both versions.
- **Repeat** — Give one viewer a separate scoreboard. Verify the second player has a health entry there. Disconnect the second player, wait several updates and query that entry again.

### F10 · Health label reload

**Fixed** · events/Scoreboards.java and SD_SMP.java

- **Before** — Changing the label left the old heart text on the scoreboard.
- **Change** — Read the configured text whenever the objective is created. Also remove persisted health objectives at startup.
- **Retest** — The objective went from the heart to LIVES on both servers. A separate 26.3 health reading of 13.25 displayed as 14.
- **Repeat** — Change health_under_name.text_after_health with players online, run /smp reload, then inspect the below-name objective. Repeat with a second label.

### F11 · Ancient debris denial message

**Fixed** · events/Events.java

- **Before** — Mining displayed the smithing-table denial.
- **Change** — Use the disable_mining_netherite message for ancient debris.
- **Retest** — With different custom messages, blocked mining returned MINING LOCKED and the smithing table returned TABLE LOCKED.
- **Repeat** — Set distinct strings for disable_mining_netherite and disable_smithing_table in error_messages.yml. Enable both restrictions and try each action in survival.

### F12 · Full inventories

**Fixed** · commands/Wand.java and error_messages.yml

- **Before** — A wand summon was announced even when the item could not be delivered.
- **Change** — Try to add a cloned wand first. When inventory space is unavailable, send the player a configurable error and skip the announcement and sound.
- **Retest** — All 36 slots were filled. The holder got a full-inventory warning and a second player saw no summon announcement. After clearing space the wand was delivered.
- **Repeat** — Fill all 36 slots with full dirt stacks, then run /wand as an operator. Compare the broadcast with inventory contents and nearby drops.

### F13 · Zero kills wording

**Fixed** · commands/subcommands/death/deathKills.java

- **Before** — The old message said the player had never been killed anybody.
- **Change** — Use the same zero-kill wording as /death kdr.
- **Retest** — Fresh player response on both versions was “You have not killed anybody yet :O”.
- **Repeat** — Run /death kills on a fresh player with zero credited kills.

## Feature coverage

| Area | Verified behavior |
| --- | --- |
| Coordinates | Set, list, send, clear, tab completion, duplicate prompts, scoped and forced deletion, location sharing, recipient isolation, unsafe teleport rejection, case, punctuation, integer limits and restart persistence. |
| Multiverse | Test and QaArena shared the overworld environment. Checked dimension defaults, --SHOWALL, current-world ordering, non-OP permission, unloading and reloading, and clearing with a world offline. |
| Click links | Replayed commands from chat packets. Tested owner, permission revocation, disconnect, unload, cross-world destinations and pagination. Of 257 links the oldest expired and the second still worked. |
| Migration | The v1.1 server file and all 75 entries across five message lists migrated. The synthetic player retained Daniel and Daniel? alongside Nether and End entries. Maven exercised 223 legacy player files and 133 coordinates. |
| Configuration | Backup creation, missing defaults, failed and retried upgrades, malformed or newer files, runtime fallback and recovery after restoring valid data. |
| Help and permissions | Help screens, /sd_smp, suggestion and hover metadata, invalid syntax, console handling, permissions granted to non-OPs and explicit denials. |
| Presentation | Default, custom and disabled MOTD and titles, welcome timing, join and quit messages, smileys, sleep success and denial, sign formatting and incomplete codes. |
| Health and deaths | Health rounding, labels, independent boards, objective cleanup, PvP and non-player totals, K/D ranges and cosmetic kill lightning enabled and disabled. |
| Restrictions | Nether and End portal cancellation and strikes, ancient debris and table controls including creative exemptions, 40 smithing results and 12 Elytra checks across dimensions. |
| Ivan and wand | Verified ownership and pet properties, wand metadata, single-hit damage, ray lightning, block explosion, named fireball, offhand and plain-stick controls, full slots and revoked permission. |

## Method and limits

**Isolation** — Used loopback-only copies of D:\Downloads\Test_Server with the supplied Paper JAR, libraries, configuration and Test world. Synthetic clients used offline mode with reduced view and simulation distances. The minimum-version runs used separate fresh Paper 1.18 worlds. No production player files were edited.

**Counting** — All 299 live checks from the earlier Paper 26.3 review were repeated. The 285 previous passes stayed green and all 14 failed checks passed. Three additions cover unauthorized wand melee and successful reload after restoring each of two invalid files. The 29 minimum-version checks and 30 Maven tests are separate. Related assertions can cover the same finding.

**Method** — Protocol clients joined, sent commands, requested suggestions, replayed click commands and read response packets. A temporary Bukkit probe inspected live entities, inventories and scoreboards and dispatched selected bed, smithing, portal, block, sign, wand and glide events. Server commands caused real player deaths. Invalid-file tests deliberately produced configuration errors in the server log.

**Build integrity** — Maven verify ran with Java 17. Removed a leftover 2025 compiler output from the build directory. The tested JAR contains 36 plugin classes and every class matches the compiled output at Java class-file level 61. The deployed copies on both versions match the rebuilt JAR byte for byte.

**Scope** — No stock Spigot instance, intermediate versions, external permission stack, production authentication, load test or physical rendering and audio checks were included. Injected event checks do not reproduce every physical interaction or complete recipe journey. The 1.18 suite is targeted.

**Existing records** — Correct attribution applies to future kills. Bukkit’s death total continues to drive reconciliation. Historical miscredited kills or scores already removed from other objectives need separate records or backups for recovery.

## SHA-256 checksums

| Artifact | SHA-256 |
| --- | --- |
| SD_SMP-2.0.0-ALPHA-03.jar | `5c93d545ffffd9e51b7c56d3f4364c2d82defc5cd2cb5ccce0840246062c786b` |
| original-SD_SMP-2.0.0-ALPHA-03.jar | `8f0055b04ebfbe7b350347af3da3da50e256e1c93280d40f891ea871ed0bc4e7` |
| SD_SMP-2.0.0-ALPHA-03-shaded.jar | `b61830df900ed7b341b9a9e09699af1afc40b2d1e8d1a990cc739110ddb1d2bb` |
| SD_SMP-2.0.0-ALPHA-02.jar | `2f9e17e967809d21f3500004a362ea18e749e4e4647f7a515c7fc241508afb95` |
| Previous ALPHA-03 · historical baseline | `4c5227e1f4c7e3792525271ab52c52905e00020d388fb8c26c75aad9851fd4b6` |
