<div align="center">

# Menhir Waystones

**English** · [Français](README.fr.md)

**Touch a standing stone once. Come back to it from anywhere.**

Waystones for Minecraft servers. Nothing to install for the players: Java, Bedrock and consoles share the same stones.

![Minecraft 26.4](https://img.shields.io/badge/Minecraft-26.4-5b8731?style=flat-square)
![Fabric](https://img.shields.io/badge/loader-Fabric-c9b28a?style=flat-square)
![Server side](https://img.shields.io/badge/players-nothing_to_install-7a5cc4?style=flat-square)
![Java and Bedrock](https://img.shields.io/badge/plays_on-Java_%2B_Bedrock-3a8fb7?style=flat-square)

<img src="docs/images/village.jpg" alt="A mossy waystone under its stone shelter in a village" width="100%">

</div>

**Contents**

- For players
  - [Three steps](#three-steps)
  - [All your places in one list](#all-your-places-in-one-list)
  - [Fifteen looks](#fifteen-looks)
  - [Make one](#make-one)
  - [Yours, the way you like it](#yours-the-way-you-like-it)
  - [On PlayStation, Xbox, Switch or a phone](#on-playstation-xbox-switch-or-a-phone)
- [For server owners](#for-server-owners)
  - [Resource pack](#resource-pack)
  - [Options](#options)
  - [Commands](#commands)
  - [Permissions](#permissions)
- [For developers](#for-developers)
- [Credits and license](#credits-and-license)

## Three steps

| 1. Find one, or build one | 2. Touch it | 3. Travel |
|:--|:--|:--|
| Some villages shelter a waystone. You can also craft yours. | Right click: it joins your list. | Open any waystone, pick another one, and you are there. |

No waiting, no loading text: you arrive in front of the stone. Your mount and the animals you lead on a leash come along.

## All your places in one list

<img src="docs/images/menu.jpg" alt="The list of waystones, with the distance and direction of the one under the mouse" width="100%">

- **Know where you go**: every waystone tells its dimension, how far it is, which way, and what the travel costs.
- **Find it fast**: write a part of its name and the list follows each letter, whatever the capitals and accents. Right
  click to keep your favorites first, sort by name, distance or last use, show one dimension only.
- **Want more?** Press the key to swap hands (F) for the exact coordinates, the biome and the owner. Shift + right
  click forgets a waystone: touch it again to get it back.

<img src="docs/images/search.jpg" alt="The search: five waystones have the letter m in their names, the favorite one comes first" width="100%">

More than 45 places? The list goes on over several pages, and arrows appear below it.

<img src="docs/images/pages.jpg" alt="The second of three pages, with the arrows to the previous and next ones" width="100%">

Travelling is free within a dimension. Going to another one costs one experience level.

## Fifteen looks

The block you craft it with chooses the look.

<img src="docs/images/styles.jpg" alt="The fifteen waystones side by side" width="100%">

<table>
<tr>
<td width="50%"><img src="docs/images/cherry.jpg" alt="A waystone in a cherry grove"></td>
<td width="50%"><img src="docs/images/badlands.jpg" alt="A red sandstone waystone in the badlands"></td>
</tr>
<tr>
<td><img src="docs/images/nether.jpg" alt="A nether brick waystone in a crimson forest"></td>
<td><img src="docs/images/end.jpg" alt="An end stone waystone in the End"></td>
</tr>
</table>

## Make one

<table>
<tr>
<th width="50%">Waystone</th>
<th width="50%">Portable waystone</th>
</tr>
<tr>
<td><img src="docs/images/recipe_waystone.png" alt="Eye of ender, then redstone, slab, redstone, then three blocks"></td>
<td><img src="docs/images/recipe_portable.png" alt="Iron ingots in the corners, eye of ender, redstone, nether star and quartz"></td>
</tr>
<tr>
<td align="center">Three blocks and a slab of the same material, two redstone dust, one eye of ender.</td>
<td align="center">Opens your list from anywhere, as often as you like.</td>
</tr>
</table>

You do not have to remember them: the recipe book shows them all as soon as you hold an eye of ender.

<details>
<summary><b>Which blocks work?</b></summary>

<br>

| Overworld | Nether and End | Precious |
|:--|:--|:--|
| Mossy stone bricks | Nether bricks | Copper block |
| Deepslate bricks | Red nether bricks | Quartz block |
| Tuff bricks | Polished blackstone bricks | Prismarine |
| Mud bricks | End stone bricks | Resin bricks |
| Andesite | | |
| Sandstone, red sandstone | | |

The slab is the one of the same material: polished for andesite and tuff, cut for sandstone, red sandstone and copper,
brick for prismarine.

</details>

## Yours, the way you like it

<table>
<tr>
<td width="50%"><img src="docs/images/settings.jpg" alt="The settings of a waystone"></td>
<td width="50%"><img src="docs/images/icons.jpg" alt="The choice of icons"></td>
</tr>
</table>

Give your waystone a name and an icon, show its name above it if you wish, and choose who may use it:

| | Who can travel to it | Who can break it |
|:--|:--|:--|
| **To discover** | The players who found it and touched it | You |
| **Public** | Everyone, right away | Everyone |
| **Private** | You and the players you pick | You and these players |

Too many places in your list? Shift + right click forgets one, and touching it again brings it back. The public waystones
of others stay, and so do those nobody else knows.

## On PlayStation, Xbox, Switch or a phone

Players who join through [Geyser](https://geysermc.org/) see the same stones and get the same choices in the windows of
their own version.

---

# For server owners

1. Put the jar of the [latest release](https://github.com/quentingimenez/menhir-waystones/releases/latest) in `mods/`, next to
   [Fabric API](https://modrinth.com/mod/fabric-api). Polymer comes with it.
2. Start the server. There is nothing else to set.

It also works in a single player world. The waystones are saved with the world, in `data/menhir/waystones.dat`.

### Resource pack

Everything works without one, the search included. With it, the waystones in the inventory are small 3D stones instead of plain blocks, and
the portable one has its own icon. The menus keep the look of the game, with real buttons, a search bar and a golden
frame around your favorites. The mod adds its files to the pack of [Polymer](https://modrinth.com/mod/polymer): to
send it to the players, install Polymer on the server and set `enabled` to `true` in `config/polymer/auto-host.json`.
Players may refuse it.

### Options

In `config/menhir.json`, or with `/menhir config`.

| Option | Default | What it does |
|:--|:--|:--|
| `xp_cost` | `0` | Levels a travel costs within a dimension |
| `cross_dimension_xp_cost` | `1` | Levels a travel costs to another dimension |
| `waystone_limit` | `0` | Waystones a player may own, 0 for no limit |
| `combat_cooldown` | `0` | Seconds without travelling after a fight, 0 for none |
| `pve_combat` | `false` | Whether monsters count as a fight too |
| `village_structures` | `true` | Waystones in new villages, after a restart |
| `paranoid_teleport` | `true` | Makes sure the arrival is not a trap |
| `paranoid_teleport_unremovable_blocks` | `[]` | Blocks which that check may not replace |
| `remove_invalid_waystones` | `true` | Forgets the waystones whose block is gone |

### Commands

| Command | What it does |
|:--|:--|
| `/menhir list` | Lists every waystone of the world |
| `/menhir remove <hash>` | Removes one, by the first characters of its hash in the list |
| `/menhir showall` | Shows you every waystone, or only yours again |
| `/menhir config help` | Explains the options |
| `/menhir config get`, `set`, `save`, `reload` | Reads, changes, writes or reads again the options |

### Permissions

| Permission | For | What it allows |
|:--|:--|:--|
| `menhir.create.place` | Everyone | Creating waystones |
| `menhir.create.global` | Everyone | Making them public |
| `menhir.create.server` | Operators | Server waystones: open to all, unbreakable for players |
| `menhir.manager` | Operators | Changing, taking over and breaking the waystones of others |
| `menhir.manager.bypass_limit` | Operators | Owning more waystones than the limit |
| `menhir.command` | Operators | Using `/menhir` |
| `menhir.showall` | Operators | Using `/menhir showall` |

# For developers

Java 25, Fabric with Mojang names, [Polymer](https://github.com/Patbox/polymer) and [sgui](https://github.com/Patbox/sgui).

| Command | What it does |
|:--|:--|
| `./gradlew verify` | Every check: build, format, unit tests, tests in a real server, generated files, known vulnerabilities, and the script which downloads Horizon (needs `python3` and `openssl`) |
| `./gradlew spotlessApply` | Formats the code |
| `./gradlew runDatagen` | Writes `src/main/generated` again: never edit it by hand |
| `./gradlew runHorizon` | Plays with the newest build of [Horizon](https://github.com/horizon-rust/horizon) and takes pictures, for a quick look. Needs Linux and a screen; `-Pscenarios=look` or `mining` plays only a part |
| `./gradlew runClientGameTest` | The same in the game of Mojang. `-Pscenarios=readme` makes the pictures of this page |
| `./gradlew clients` | Both, one after the other. No release goes out without them |

GitHub runs `verify` on every pull request and every push to `main`, and plays both games every night: the players of
Horizon get each of its new builds, which nothing here announces. To publish a version, raise `mod_version` in
`gradle.properties`, merge it, then push the tag `v<mod_version>`: the jar is released once `verify`
and both games pass on it.

The texts are in `src/main/resources/data/menhir/lang` (`data`, not `assets`: the server translates them for each player).
English and French are complete, Russian and Traditional Chinese are not.

# Credits and license

The look of the stones comes from [KawaMood's Waystones](https://modrinth.com/datapack/waystones-data-pack). Its files, in
`src/main/resources/kawamood` and `src/main/resources/assets/menhir/textures/block/engraving`, keep their license,
[CC BY-NC-SA 4.0](src/main/resources/kawamood/LICENSE.md): **no commercial use**.

The code is under the [MIT license](LICENSE).
