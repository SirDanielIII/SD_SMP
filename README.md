# SD_SMP

A lightweight Spigot plugin that adds quality-of-life tools for your SMP server, from custom MOTDs and welcome titles to feature-rich coordinate management system and
player death/kill statistics.

### 🧪 Version Compatibility

SD_SMP requires **Minecraft 1.18 or newer** and **Java 17 or newer**.
Use the Java version required by your server if it needs a newer runtime.
The plugin targets the Spigot 1.18 API and runs on compatible Paper servers.
See the [regression report](SD_SMP-test-report.md) for tested server builds and coverage.

---

## 📋 Table of Contents

1. [Features](#-features)
2. [Commands](#-commands)
3. [Configuration](#-configuration)
4. [Permissions](#-permissions)

---

## 🔧 Features

All of these are toggleable or editable in `config.yml`:

- 📝 **Server MOTD**
- 👋 **Join/Welcome Message** (title & subtitle)
- 💤 **Custom Join / Quit / Sleep Messages**
- ⚡ **Lightning on Player Kill**
- ⛔ **End-Portal Entry Toggle**
- ⚠️ **Netherite & Elytra Balancing**
- 🗺️ **Coordinate Manager** (`/coords`)
- ⚔️ **Death & Kill Statistics** (`/death`)
- 🐶 **"Ivan" Pet Summoner** (`/ivan`)
- 💀 **Wand of the Gods** (`/wand`)

---

## 💬 Commands

### `/smp`

> Lists all SD_SMP subcommands.

### `/coords`  — Coordinate Management System

```txt
/coords set <name> here [--force]
/coords set <name> <x> <y> <z> [dimension [world]] [--force]
/coords list <name|all> [dimension [world]] [page]
/coords list <name|all> [dimension] --SHOWALL [page]
/coords send here <players...>
/coords send <name> [dimension [world]] [--] <players...>
/coords clear <name|all> [dimension [world]] [--force]
/coords track <name> [dimension [world]]
/coords track stop
/coords teleport [back|forward|page]
```

Save your current block with `/coords set base here`. You can also use integers or relative offsets, as in
`/coords set entrance ~5 ~ ~-2`. Names are case-sensitive single words. Punctuation is preserved, so
`Daniel` and `Daniel?` can coexist in the same world. Bukkit treats periods as path separators and the
exact key `==` as a serialization marker. Both are rejected, as are blank names and control characters.
The names `all`, `here` and names starting with `--` are reserved. Saving the same name in the
same world asks for confirmation. Use `/coords set base here --force` to replace it directly.

| Example | Result |
| --- | --- |
| `/coords list base` | Shows every loaded world with a matching name, current world first. |
| `/coords list all overworld` | Lists the main overworld only. |
| `/coords list all overworld --SHOWALL 2` | Shows page 2 across all loaded overworlds. Page numbers start at 1. |
| `/coords set base 10 64 -5 overworld SnowyMountainArena` | Saves in a specific world, even when you're elsewhere. |
| `/coords send base Alex Sam` | Sends a unique match or asks you to choose between worlds. |
| `/coords send base overworld SnowyMountainArena Alex` | Sends the arena's base to Alex. |
| `/coords clear base` | Deletes a unique match or asks which world to clear it from. |
| `/coords clear all nether` | Asks before clearing the main Nether. |
| `/coords track base` | Tracks the base saved in your current world, even when other worlds have a base. |
| `/coords teleport back` | Returns to the previous position, including your starting point on the first trip. |
| `/coords teleport forward` | Revisits the next location after going back. |

Saved names are sorted alphabetically across loaded worlds before pagination. Matching names show the
current world first. Sorting only affects the displayed results and tab completion. It leaves YAML order intact.

#### Clickable list actions in 2.1.0

Each result from `/coords list` offers the actions you have permission to use.

| Button | What happens |
| --- | --- |
| **Track** | Starts a private trail to that save. Appears only for coordinates in your current world. |
| **Share** | Fills in `/coords send` with the coordinate and world. Add one or more player names with Tab, then press Enter to send. |
| **Delete** | Shows the exact name, position and world. Choose **Confirm** within 60 seconds to delete that save or **Cancel** to keep it. |

Only the newest delete prompt works. Changing the save or disconnecting invalidates the prompt.
Typed `/coords clear <name>` still clears a unique match immediately. Bulk clears still ask for confirmation
unless you use `--force`.

List buttons can also target legacy saves with spaces or reserved names. For these names, Share fills
in a personal link instead of the name. Add recipients as usual. If a link expires, run `/coords list` again.

Without a dimension, `set` uses your current world. An explicit `overworld`, `nether` or `the_end` selects the
main world for that dimension unless you also specify a world. Use the world's actual environment, even for
Multiverse worlds. Use Tab to complete a world name or its UUID. Put `--` before recipients if a player shares
a dimension or world name, as in `/coords send base overworld -- Alex`.

`/coords clear all` affects all **loaded** worlds. Adding `--force` skips bulk confirmation.
Unloaded worlds' coordinates stay in the player file and reappear when the world loads with the same UUID.
When upgrading version 1 player files, locations for a missing main dimension stay under their original keys
until the dimension is available during a player join or `/smp reload`.

#### Tracking

`/coords track base` shows the name, position, world and coloured dimension above your hearts. A short
trail of blue particles points toward the destination, fades and repeats. Only you see the trail.
Tracking and its tab suggestions are limited to your current world.

Tracking ends when you reach the destination, run `/coords track stop`, change worlds or disconnect. To change targets,
track another saved name. Tracking uses the position at the time you start. To track a coordinate named
`stop`, include its dimension, as in `/coords track stop overworld`. The server setting
`coords_tracking_radius` defaults to 3 blocks, includes vertical distance and applies to active trackers
on `/smp reload`. Invalid or nonpositive values use the default.

#### Teleport history

Players with `sd_smp.coords.teleport` can click the numbers in chat to teleport to the displayed block.
This uses the exact saved position, so check the destination for hazards first. Links are personal and
expire on disconnect or after 256 newer links.

`/coords teleport` shows the last 100 positions from successful coordinate teleports in this session,
newest first. The arrow marks your current history entry. Click a row to jump there or use
`/coords teleport back` and `/coords teleport forward`. If you walk between teleports, your departure
point is included too. A new trip from a coordinate link clears any forward history. A cancelled or failed
teleport leaves the history unchanged. Tracking, history and links stay in memory until you disconnect
or the plugin shuts down.

### `/death`  — Player Death & Kill Statistics

```txt
/death kdr       → Kill-death ratio  
/death kills     → Player kill count  
/death player    → PVP death count  
/death nonplayer → Mob/non-player death count  
/death total     → Lifetime death count  
```

### `/ivan`  — Summoning an "Ivan"

```txt
/ivan dog    → Summon a dog named Ivan  
/ivan donkey → Summon a donkey named Ivan  
```

### `/wand`  — The Wand of the Gods

```txt
/wand → Summon a powerful wand (one-tap, explosions, etc.)  
```

Without `sd_smp.god.wand`, running `/wand` gives a permission error. If you already have a wand
and use it without permission, clicking with it in your main hand or hitting an entity instantly
kills you in a flash of lightning. The global death message reads “God looked upon [player_name]
and said, 'aw hell naw.'”

If your inventory is full, make room and run the command again.

---

## ⚙️ Configuration

### Upgrading from v1.1

SD_SMP upgrades the server files on startup or `/smp reload`. Player files upgrade when the player
joins or is online during a reload. A version upgrade keeps the original beside the new file as
`config-old.yml` or `<uuid>-old.yml`. Existing backups are numbered separately. Keep a full backup of
the plugin data folder before upgrading.

If a player file fails to load, `/smp reload` reports how many files failed. Valid settings
and the other players' files still load. Check the server log for the affected files.

- Legacy MOTD and welcome text use `&` colour codes. Custom message lists move to `messages.yml`.
  Existing lists in that file take precedence. Empty lists use built-in messages at runtime.
- Bukkit supplies the lifetime death total. If it is lower than the saved PvP count, the PvP count
  is capped at the total. Remaining deaths count as non-player deaths.
- Coordinates migrate when the main world for their dimension is available. Valid keys keep their
  original spelling and punctuation. If the destination already contains the exact name, the incoming
  entry gets the first free suffix starting with `_2`. Renames appear in the server log.
  Use the buttons in `/coords list all` for legacy names with spaces or reserved words that conflict
  with the single-word command syntax.
- Unchanged files keep their formatting. Rewriting YAML may drop inline comments.

### Adding a config migration

For a new setting, add its default to the appropriate file in `src/main/resources`. The next reload
fills missing keys recursively. Existing values, including `false`, `0` and empty strings, stay intact.

For a rename or format change, increase that file's `config-version` by one. Keep earlier cases in
the corresponding subclass under `configuration/configs`. For example, a version 2 to 3 rename in
`ConfigMain.migrate` would add this case before `default`.

```java
case 2 -> move("welcome.stay", "welcome.duration");
```

Update the setting's reader in `ConfigManager` and add a regression test in `ConfigMigrationTest`.
`ConfigYML.update()` runs each step in order, advances the version, calls `normalize`, fills missing
defaults and saves the result. Keep each step in memory. A missing step or newer version stops the
upgrade for that file. Use `normalize` for repairs that must run again on subsequent reloads.

Run `mvn clean verify` to test the migration against copies of the v1.1 fixtures and verify the build.

### Settings

The following are the config files, where you can edit the plugin's settings, messages, and error messages!

<details>
<summary>config.yml</summary>

```yaml
# --- DO NOT TOUCH THIS ----------------
config-version: 2
# --------------------------------------
# COLOUR FORMATTING GUIDE (Colours require string to be surrounded by quotes)
#  &0	Black
#  &1	Dark Blue
#  &2	Dark Green
#  &3	Dark Aqua
#  &4	Dark Red
#  &5	Dark Purple
#  &6	Gold
#  &7	Gray
#  &8	Dark Gray
#  &9	Blue
#  &A	Green
#  &B	Aqua
#  &C	Red
#  &D	Light Purple
#  &E	Yellow
#  &F	White
#  &K	Obfuscated (Magic / Enchantment Table)
#  &L	Bold
#  &M	Strikethrough
#  &N	Underline
#  &O	Italic
#  &R	Reset
#  \n   Next Line

# CUSTOM COLOURS
# Add '&' before hex code (not case-sensitive)
# Example for Pink: &#FFC0CB or &#ffc0cb
# --------------------------------------

# --------------------------------------
# General Configuration
# --------------------------------------
# Name that appears in /smp command
name: '&#f50057&LSMP'

# Mostly for logging purposes
cmd_header: '&A[&FSD_SMP&A]'

# Message Of The Day - Individual Servers ONLY
# If your server is running in a proxy server (BungeeCord, Waterfall, etc),
# the following WILL NOT SHOW IN THE SERVER LISTING!!!
motd:
  enabled: true
  line_1: A Minecraft SMP
  line_2: ''

# Welcome message when you join
# The numbers below is time in ticks
welcome:
  enabled: true
  title: '&FHello There'
  subtitle: '&6Welcome to the SMP :)'
  fade_in: 20
  stay: 70
  fade_out: 20

# How many lines in the body are shown at a time when text in the chat is paginated
# Note 1: This ignores the two lines from the header and footer
# Note 2: /coords list will require this
lines_per_paginated_chat: 18

# /coords track stops within this many blocks of the destination (positive, includes height).
coords_tracking_radius: 3.0

# --------------------------------------
# Gameplay Changes
# --------------------------------------
# Enable colour codes (E.G. &C) and hex values (E.G. &#0085F5) for signs.
sign_colour_codes: true

# Like PVP servers. The lightning won't destroy anything and/or create fire
lightning_on_player_kill: true

# Prevents a player from entering a portal
disable_nether_portal: false
disable_end_portal: false

# Netherite related toggles
disable_mining_netherite: false
disable_smithing_table: false
disable_crafting_netherite_tools: false
disable_crafting_netherite_armour: false

# Option to disable players flying with an Elytra
elytra_flight:
  overworld: true
  nether: true
  the_end: true

# --------------------------------------
# Scoreboards
# --------------------------------------
# Health Display Under Nametag
# update_interval is in ticks
health_under_name:
  enabled: true
  text_after_health: '&C❤'
  update_interval: 5

# --------------------------------------
# Custom Messages
# → See messages.yml to add/remove specific messages
# --------------------------------------
custom-join-messages-enable: true
custom-join-messages-clr: '&E'
# Put a ':)' at the end of each join message
custom-join-messages-smiley-face: true

custom-quit-messages-enable: true
custom-quit-messages-clr: '&C'

custom-sleep-messages-enable: true
custom-sleep-messages-clr: '&B'
```

</details>

<details>
<summary>error_messages.yml</summary>

```yaml
# Has not been finalized for coords-rework branch
# https://github.com/SirDanielIII/SD_SMP/blob/master/src/main/resources/messages.yml
```

</details>

<details>
<summary>messages.yml</summary>

```yaml
# Has not been finalized for coords-rework branch
# https://github.com/SirDanielIII/SD_SMP/blob/master/src/main/resources/error_messages.yml
```

</details>

### Default Player Config

<details>
<summary>Click here to see a player's default config!</summary>

```yaml
# --- DO NOT TOUCH THIS ----------------
config-version: 2
# --------------------------------------
uuid: ''
name: ''
kills: 0
death_by_player: 0
death_by_nonplayer: 0
death_total: 0
coordinates: [ ]
```

</details>

---

## 🔐 Permissions

| Node                     | Description                  | Default |
|--------------------------|------------------------------|---------|
| `sd_smp.god.wand`        | Use the Wand of the Gods     | `op`    |
| `sd_smp.ivan.*`          | All Ivan summoning commands  | `op`    |
| `sd_smp.ivan.dog`        | Summon a dog                 | `op`    |
| `sd_smp.ivan.donkey`     | Summon a donkey              | `op`    |
| `sd_smp.coords.*`        | All coords commands          | `op`    |
| `sd_smp.coords.set`      | `/coords set`                | `true`  |
| `sd_smp.coords.list`     | `/coords list`               | `true`  |
| `sd_smp.coords.clear`    | `/coords clear`              | `true`  |
| `sd_smp.coords.send`     | `/coords send`               | `true`  |
| `sd_smp.coords.teleport` | Chat teleports and history   | `op`    |
| `sd_smp.coords.track`    | Track a saved coordinate     | `true`  |
| `sd_smp.death.*`         | All death commands           | `true`  |
| `sd_smp.death.kdr`       | `/death kdr`                 | `true`  |
| `sd_smp.death.kills`     | `/death kills`               | `true`  |
| `sd_smp.death.player`    | `/death player`              | `true`  |
| `sd_smp.death.nonplayer` | `/death nonplayer`           | `true`  |
| `sd_smp.death.total`     | `/death total`               | `true`  |

---
