# ItemPhysic Lite Legacy

**English** | [简体中文](README.zh-CN.md)

Lightweight dropped-item physics for **Minecraft 1.7.10 / Forge** — a purely client-side visual mod.

Items you throw on the ground now **lie flat**, **tumble** while they fly and **settle** when they land, instead of
hovering upright and bobbing up and down like in vanilla.

> Same idea as CreativeMD's [ItemPhysic Lite](https://modrinth.com/mod/itemphysic-lite): **only the rendering pose
> changes, the server-side item entity is never touched**.
> Everything the full [ItemPhysic](https://modrinth.com/mod/itemphysic) (1.7.10 port:
> [ItemPhysic Legacy Unofficial](https://github.com/kotmatross28729/ItemPhysic-Legacy-Unofficial)) does beyond that —
> burning, floating, the pickup panel, item lists, a config GUI — is deliberately **not** here. That is what makes it
> "lite".

| Vanilla | ItemPhysic Lite Legacy |
|---|---|
| ![Vanilla: items hover upright](docs/before-vanilla.png) | ![Lite: items lie flat on the ground](docs/after-lite.png) |

Same scene, same camera: wooden sword, stone block, potion, a stack of five arrows, diamond, enchanted diamond sword.

## Features

- **Lies flat** — 2D items become 0.5×0.5 cards lying on the floor, centered on the item entity, bottom face on the
  block surface
- **Tumbles in flight** — airborne items flip and spin proportional to their speed, then smoothly rotate flat and
  stop on landing
- **No hovering** — vanilla's bobbing (`shouldBob`) and camera-facing billboard rotation are gone
- **Stacks** — the vanilla 1/2/3/4/5 copy tiers are kept; extra copies stack up as a small pile of cards
- **3D block items** — stay upright, rest on the floor instead of floating, and follow the item's facing
- **Vanilla render details preserved** — enchantment glint, multi-pass items (potions), block-atlas items, item
  colours and UVs are all replicated rather than approximated
- **Custom `IItemRenderer`s** (Tinkers' tools and other 3D models) are handed back to the vanilla renderer untouched

## What it deliberately does not do

| | ItemPhysic (full / Legacy Unofficial) | This mod |
|---|---|---|
| Items lie flat / tumble | ✅ | ✅ |
| Float / sink in liquids, burning, explosion resistance, item lists | ✅ | ❌ vanilla behaviour |
| Pickup panel, durability, despawn timer, … | ✅ | ❌ vanilla behaviour |
| Server involvement | ✅ | ❌ client-side only |
| Runtime dependencies | UniMixins / CreativeCore | **none** |
| Implementation | Mixin + coremod | swaps the `EntityItem` renderer in `RenderManager` |

## Install

1. Minecraft 1.7.10 + Forge 10.13.4.1614
2. Download `itemphysiclite-v1.0.0.jar` from [Releases](https://github.com/Omgise/ItemPhysicLiteLegacy/releases) and
   drop it into `mods/`
3. That's it. **Servers do not need it** (installing it there is harmless — it does nothing)

## Configuration

`config/itemphysiclite.cfg` is generated on first launch:

| Option | Default | Description |
|---|---|---|
| `enabled` | `true` | Turn off to get the vanilla renderer back (useful for comparisons and debugging) |
| `rotationSpeed` | `1.0` | Multiplier for the spin/tumble animation; `0` freezes every item in its resting pose |
| `restOffset` | `-0.12` | Vertical offset from the entity origin to the card. An item entity's `posY` is the centre of its 0.25-high hitbox, so `-0.12` puts the card exactly on the floor |
| `vanillaRendered` | empty | Item registry names (e.g. `minecraft:ender_pearl`) that should keep the vanilla look |

## Compatibility

- **No bytecode changes at all** — no Mixin, no coremod, nothing happens during class loading. The dropped-item
  renderer is replaced in `postInit` through Forge's own
  `RenderingRegistry.registerEntityRenderingHandler(EntityItem.class, …)`.
- Because of that, it does not fight with mods that inject into `RenderItem` (this mod never goes through
  `RenderItem`). With other mods that *also* replace the `EntityItem` renderer, the last one loaded wins.
- Tested in game together with Beddium (`-j8`) and UniMixins.
- **Known limitations**: items in water/lava still float the vanilla way (this mod does not change physics); items on
  non-full blocks such as snow layers or slabs may clip slightly — tune `restOffset` if it bothers you.

## Debug / self-test

```bat
:: Creates a superflat creative world, drops a row of test items in front of the player and logs SELFTEST_READY
-Ditemphysiclite.selftest=true

:: Renders the same scene with the vanilla renderer, for before/after screenshots
-Ditemphysiclite.selftest.vanilla=true

:: Only spawn one kind of item: stone / sword / enchanted / potion / arrows / diamond / flower
-Ditemphysiclite.selftest.scene=sword

:: Pin the initial resting angle to 0 so screenshots are comparable between runs
-Ditemphysiclite.selftest.spin0=true
```

## Building

```bat
cd path\to\ItemPhysicLiteLegacy
set JAVA_HOME=C:\Java\zulu-25
gradlew.bat build
```

The artifact is `build/libs/itemphysiclite-<git tag>.jar` (the version comes from the git tag, so tag before
building, e.g. `git tag v1.0.0`).

## License

GPL-3.0, the same licence as ItemPhysic-Legacy-Unofficial — see [LICENSE](LICENSE).

Credits / inspiration: CreativeMD's ItemPhysic and ItemPhysic Lite, and kotmatross28729's 1.7.10 legacy port.
This is an independent implementation: it contains no code copied from, or decompiled out of, either of them.
