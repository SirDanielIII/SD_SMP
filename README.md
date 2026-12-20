# SD_SMP

Save your base in one world, share a stronghold in another and follow a private particle trail back home.
SD_SMP adds multi-world coordinates, PvP stats and custom gameplay settings to Minecraft survival servers.

**2.0.0** · **Spigot or Paper 1.18+** · **Java 17+** · Optional Multiverse-Core support

[Features](#features) · [Coordinates](#coordinates) · [Commands](#commands) · [Server setup](#server-setup) · [Permissions](#permissions) · [Development](Development.md)

## Features

| Feature | What you can do |
| --- | --- |
| 🗺️ Coordinates | Save locations by world, share them privately and track them on foot. Players with teleport permission can also revisit recent stops. |
| ⚔️ Combat | Show health under player names, track kills and deaths, and mark a PvP kill with a flash of lightning. |
| 👋 Messages | Customise the server MOTD, welcome titles and random join, quit and sleep messages. Use colour codes and hex colours on signs. |
| 🛡️ Survival rules | Restrict portals, ancient debris mining, smithing and Netherite upgrades. Set Elytra flight rules per dimension. |
| 🐾 Ivan | Summon a tamed dog or a saddled donkey with a chest. Both are named Ivan. |
| ⚡ Wand of the Gods | Call down lightning, shoot fireballs or blast a block. Using the wand without permission triggers a lethal lightning strike. |

## Coordinates

Stand at your base and run `/coords set base here`. Open `/coords list all` to see your saves in alphabetical order. Each row shows the actions you have permission to use.

```text
base [128 64 -32] in Survival  [Track] [Share] [Delete]
```

- **Track** draws a trail of blue particles towards a save in your current world. The action bar above your hearts shows the name, coordinates, world and dimension. Only you see the trail.
- **Share** fills in `/coords send` with the selected location and world. Add player names with Tab, then press Enter to send.
- **Delete** shows the selected save and asks you to **Confirm** or **Cancel**. Only the latest prompt works. It expires after 60 seconds, when you replace the save or when you log out.

With `sd_smp.coords.teleport`, click the numbers to teleport. Check the landing area for hazards first.
Open `/coords teleport` to click a previous stop from this session, or use `/coords teleport back` and `/coords teleport forward`.

### Playing across worlds

You can have a `base` in both `Survival` and `Arena`. When you list matching names, your current world comes first. Sending or clearing `base` selects a unique match automatically or asks which world to use.

| Try this | What happens |
| --- | --- |
| `/coords set base 10 64 -5 overworld Arena` | Saves a base in Arena, even while you're in Survival. |
| `/coords list base` | Shows every matching base in loaded worlds. |
| `/coords list all overworld` | Lists the main overworld only. |
| `/coords list all overworld --SHOWALL 2` | Shows page 2 across all loaded overworlds. |
| `/coords send base overworld Arena Alex Sam` | Shares the Arena base with Alex and Sam. |
| `/coords track base` | Tracks the base in your current world. |

<details>
<summary>Full coordinate syntax and naming rules</summary>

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

- Use a single, case-sensitive word. `Daniel` and `Daniel?` can coexist. Avoid periods, control characters, the exact name `==`, the reserved words `all` and `here`, and names beginning with `--`.
- Use integers or relative offsets such as `/coords set entrance ~5 ~ ~-2`. Saving over an existing name in the same world asks for confirmation. `/coords set base here --force` skips it.
- Saving defaults to your current world. A dimension alone selects its main world. Use `overworld`, `nether` or `the_end` and Tab to complete the world name or UUID. Use `custom` with an explicit world for a custom environment.
- Put `--` before recipients if a player shares a dimension or world name, as in `/coords send base -- nether`.
- Track another save to switch targets. Tracking stops on arrival, world change, logout or `/coords track stop`. To track a save named `stop`, include its dimension, as in `/coords track stop overworld`.
- **Typed `/coords clear base` deletes a unique match immediately.** `/coords clear all` asks before clearing all loaded worlds. Limit it with a dimension or world, or add `--force` to skip bulk confirmation.

</details>

## Commands

Run `/smp` for the full command list or `/coords` for coordinate help.

| Command | What it does |
| --- | --- |
| `/death kills` · `/death kdr` | Check your player kills and PvP kill/death ratio. |
| `/death player` · `/death nonplayer` · `/death total` | See deaths caused by players, other deaths or your lifetime total. |
| `/ivan dog` · `/ivan donkey` | Summon Ivan. |
| `/wand` | Receive the Wand of the Gods. Leave an inventory slot free. |
| `/smp reload` | Apply settings and reload online players' files. |

<details>
<summary>What happens if someone borrows the wand?</summary>

Without `sd_smp.god.wand`, running `/wand` gives a permission error. If you already have the wand and use it in your main hand or hit an entity with it, lightning strikes you dead. Everyone sees the message in chat.

> God looked upon [player_name] and said, 'aw hell naw.'

</details>

## Server setup

**Upgrading from v1.1?** Back up `plugins/SD_SMP/` before replacing the JAR. See [how existing saves and settings migrate](Development.md#upgrading-from-v11).

1. Choose a Java runtime that meets both the plugin's Java 17 minimum and your server's requirements.
2. Stop the server, place one copy of `SD_SMP-2.0.0.jar` in `plugins/` and start the server. You can [build the JAR with Maven](Development.md#build-and-test).
3. Edit the generated files in `plugins/SD_SMP/`, then run `/smp reload`.

| File | What to change |
| --- | --- |
| [config.yml](src/main/resources/config.yml) | Gameplay rules, titles, chat page size and the tracking radius. `coords_tracking_radius` defaults to 3 blocks, including height. |
| [messages.yml](src/main/resources/messages.yml) | Join, quit and sleep messages, plus phrases for death and kill statistics. |
| [error_messages.yml](src/main/resources/error_messages.yml) | Error messages and their colours. Leave the protected command syntax intact. |

## Permissions

By default, everyone can manage their own saves, share locations, follow trails and check their stats. Teleporting, summoning Ivan, using the wand and reloading settings default to operators.

<details>
<summary>All permission nodes and defaults</summary>

| Node                     | Description                  | Default |
|--------------------------|------------------------------|---------|
| `sd_smp.smp.reload`      | `/smp reload`                | `op`    |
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
| `sd_smp.death.*`         | All death commands           | `op`    |
| `sd_smp.death.kdr`       | `/death kdr`                 | `true`  |
| `sd_smp.death.murders`   | `/death kills`               | `true`  |
| `sd_smp.death.player`    | `/death player`              | `true`  |
| `sd_smp.death.nonplayer` | `/death nonplayer`           | `true`  |
| `sd_smp.death.total`     | `/death total`               | `true`  |

The wildcard nodes default to operators. Each individual `/death` permission defaults to everyone.

</details>

For build instructions, storage details, config migrations and regression checks, see [Development](Development.md).
