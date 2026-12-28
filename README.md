# Server-Side Waystones (sswaystones)

Polymer-based server sided Waystone mod, with Geyser and vanilla client support. (inspired by the now-archived [Wraith Waystones Polymer Port](https://modrinth.com/mod/polymer-ports-waystones))

![Picture of the in-game waystone, used for the project icon](src/main/resources/assets/sswaystones/icon.png)

## Features
- Server-side Waystone blocks that allow you to teleport long distances and across dimensions.
- Feature-full GUIs for both Bedrock and Java players, using forms and chest GUIs respectively.
- New waystones are numbered: W-001, W-002... A number is never given twice.
- The list tells how far each waystone is, which way to go and what the travel costs. The key to swap hands (F) adds the
  exact coordinates, the biomes, the owners and how to forget a waystone, until it is pressed again. Bedrock players
  only get the distance and the way.
- Waystones can have up to 32 character long names. Their owner chooses who may travel to them: the players who found them, everyone, or only some players.
- Players can only break their own waystones, the public ones, and the private ones they are invited to. Those of the
  server are for the operators.
- Players can forget the waystones "to discover" they found, and their own ones or the private ones they were invited to
  as long as someone else still has them in their list. They
  come back when touched again.
- The mod works on both servers and singleplayer worlds, and all storage data is held in the world itself.

## Recipes
*Recipe for the Waystone*

|          |              |          |
|:--------:|:------------:|:--------:|
|          | Eye of Ender |          |
| Redstone |     Slab     | Redstone |
|  Block   |    Block     |  Block   |

The recipe book shows these recipes as soon as you get an Eye of Ender.

The block chooses the look: mossy stone bricks, deepslate bricks, tuff bricks, mud bricks, resin bricks,
sandstone, red sandstone, prismarine, nether bricks, red nether bricks, polished blackstone bricks, end stone bricks,
andesite, copper or quartz. The slab is of the same material: the polished one for tuff and andesite, the cut one for
sandstone, red sandstone and copper, and the brick one for prismarine.

*Recipe for the Portable Waystone*

![Recipe for the Portable Waystone](assets/portable_waystone_recipe.png)

# Configuration
The file is saved in `config/sswaystones.json`, and can be edited either manually or by commands.
- `/sswaystones config set [key] [value]` (sets a configuration option and saves it)
- `/sswaystones config get [key]` (gets the value of a configuration option)
- `/sswaystones config help` (lists all configuration options)
- `/sswaystones config reload` (loads configuration from disk)
- `/sswaystones config save` (saves configuration to disk)

# Resource pack
The mod works without a resource pack: the waystones in the inventory then look like their middle block, and the portable
one like a shimmering ender eye. With the pack, their icons are small waystones in 3D, and the portable one is a violet
stone with a green glowing sign. Bedrock players never use it.

The mod adds its files to the pack made by [Polymer](https://modrinth.com/mod/polymer), but does not send it. To send
it, install Polymer on the server and set `enabled` to `true` in `config/polymer/auto-host.json`. Players may refuse it.

# Permissions
- `sswaystones.manager`: Allows the player to edit and steal *all* waystones, and to break those which are not "server-owned". (requires op by default)
- `sswaystones.manager.bypass_limit`: Allows the player to own more waystones than the limit. (requires op by default)
- `sswaystones.command`: Gives access to the /sswaystones command. (requires op by default)
- `sswaystones.showall`: Allows the player to see every waystone with `/sswaystones showall`. (requires op by default)
- `sswaystones.create.place`: Allows the player to create waystones. (enabled by default)
- `sswaystones.create.global`: Allows the player to open their waystones to everyone. (enabled by default)
- `sswaystones.create.server`: Allows the player to create and break "server-owned" waystones. (requires op by default)

## Contributing
If there is a bug you would like to fix or a feature you'd like to propose, you may make a Pull Request and it will be reviewed.

`./gradlew verify` runs every check: build, format, unit tests, tests inside a real server, and generated files.
`./gradlew spotlessApply` formats the code. `./gradlew runClientGameTest` takes pictures of the menus and the blocks; it
needs a screen.

### Translating
If you would like to translate this mod into another language, you can do so by creating its respective language file in `src/main/resources/data/sswaystones/lang` and making a PR, all of the keys are in the default `en_us.json` and you can find a tutorial on how translations work on the [Fabric Wiki](https://fabricmc.net/wiki/tutorial:lang). (just make sure you make it in the `data` folder and not `assets`!)

> [!NOTE]  
> I will not *maintain* added languages, so they may fall out of date as new features are added!

## Credits
The waystones look like those of [KawaMood's Waystones](https://modrinth.com/datapack/waystones-data-pack). The files in
`src/main/resources/kawamood` and `src/main/resources/assets/sswaystones/textures/block/engraving` are adapted from it and
keep its license, CC BY-NC-SA 4.0 (non-commercial use only). The rest of the mod is under the MIT license.

Only the five `icons` of the waystones without KawaMood's engraving come from elsewhere,
[Minecraft-Heads](https://minecraft-heads.com/).
