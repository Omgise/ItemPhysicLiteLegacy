# ItemPhysic Lite Legacy

**English** | [简体中文](README.zh-CN.md)

Dropped-item physics for **Minecraft 1.7.10 / Forge**, the light way.

Items thrown on the ground **lie flat**, **tumble** while they fly and **settle** when they land, instead of
hovering upright and bobbing around like in vanilla. The pose is the same one the original ItemPhysic uses — this mod
simply leaves out everything that is not rendering.

> Same scope as CreativeMD's [ItemPhysic Lite](https://modrinth.com/mod/itemphysic-lite): the dropped-item pose is the
> point of the mod, plus two small lifecycle options (landing sounds and a configurable despawn timer).
> The full [ItemPhysic](https://modrinth.com/mod/itemphysic) (1.7.10 port:
> [ItemPhysic Legacy Unofficial](https://github.com/kotmatross28729/ItemPhysic-Legacy-Unofficial)) additionally does
> burning/float lists, the pickup panel and custom throwing — none of that is here.

| Vanilla | ItemPhysic Lite Legacy |
|---|---|
| ![Vanilla: items hover upright](docs/before-vanilla.png) | ![Lite: items lie flat on the ground](docs/after-lite.png) |

Same scene, same camera: wooden sword, stone block, potion, a stack of five arrows, diamond, enchanted diamond sword.

## Features

- **Lies flat** — the sprite card is rotated onto the floor and centred on the item entity, exactly like ItemPhysic
- **Tumbles in flight** — airborne items rotate around their horizontal axis proportional to the frame time, and snap
  back to flat as soon as they are on the ground
- **No hovering** — vanilla's bobbing (`shouldBob`) and camera-facing billboard rotation are cancelled
- **Stacks** — the vanilla 1/2/3/4/5 copy tiers are kept; extra copies pile up as a small stack of cards
- **3D block items** — stay upright, rest on the floor, and follow the item's yaw / tumble
- **Mod-provided 3D models** — items listed in `flatRendererItems` (Avaritia's cosmic items by default) get the same
  flat pose; everything else keeps the pose its own renderer chooses, so mods with effects around their drops are safe
- **Centred on the shadow, model by model** — a model that is not built around its pivot (Thaumcraft's wand is modelled
  from one end) is measured once off screen and moved onto its drop shadow; the measurement is per item and per NBT
  variant, so every wand rod lands on its own shadow
- **Drops a mod presents itself stay as that mod draws them** — Thaumcraft's special drops (the Primordial Pearl its
  eldritch bosses drop) draw their own burst and hand the item to a renderer of their own; those keep the vanilla
  floating card inside the effect instead of lying flat underneath it. A pearl you throw yourself is an ordinary drop
  and still lies flat
- **Avaritia Expanded's immortal-drop glow** — the flat star replaces that mod's own burst and takes its colour straight
  from it: `02_immortalItemGlow` switches it, `03_immortalItemGlowColor` picks `rainbow` (default) or a `#RRGGBB` colour,
  and `off` hides it. Like the mod's star it is drawn additively, so a red glow over grass reads warmer than it looks in
  the config
- **Vanilla rendering untouched** — the pose is injected into `RenderItem` itself, so atlas binding, item colours,
  enchantment glint, multi-pass items, block-item scaling and the Forge `IItemRenderer` hook all keep working
- **Landing sounds** — items play the step sound of the block they land on (configurable), including partial blocks
  such as snow layers and slabs. A sound is only played after a real fall, once per landing, so bouncing items do not
  retrigger it
- **Configurable despawn timer** — instead of vanilla's fixed 6000 ticks (configurable or disableable)
- **Tinkers' Construct** — dropped tools lie flat too (works with the GTNH fork and the original 1.7.10 build)

A Thaumcraft staff lying flat: the model is measured at runtime, so even a model built from one end sits on its drop
shadow, for every rod.

![A flat Thaumcraft staff centred on its drop shadow](docs/wand-shadow.png)

## What it deliberately does not do

| | ItemPhysic (full / Legacy Unofficial) | This mod |
|---|---|---|
| Items lie flat / tumble | ✅ | ✅ |
| Landing sounds, despawn timer | ✅ | ✅ |
| Float / sink in liquids, burning, explosion resistance, item lists, sulfuric acid | ✅ | ❌ vanilla behaviour |
| Pickup panel, custom throwing | ✅ | ❌ not implemented |
| Server involvement | ✅ | only for the despawn timer |
| Runtime dependencies | UniMixins / CreativeCore | **UniMixins** |
| Implementation | mixins + coremod | mixins into `RenderItem`, `ForgeHooksClient` and `EntityItem` |

## Install

1. Minecraft 1.7.10 + Forge 10.13.4.1614
2. **UniMixins** in `mods/` — the jar declares it as a required dependency
3. Download `itemphysiclite-v1.2.0.jar` from [Releases](https://github.com/Omgise/ItemPhysicLiteLegacy/releases) and
   drop it into `mods/`
4. That's it. Servers only need it if you want the despawn timer to apply there; everything visual is client-side

## Configuration

`config/itemphysiclite.cfg` is generated on first launch:

| Option | Default | Description |
|---|---|---|
| `enabled` | `true` | Turn off to get the vanilla pose back (useful for comparisons and debugging) |
| `rotationSpeed` | `1.0` | Multiplier for the tumble animation; `0` freezes the tumble completely |
| `enableItemDespawn` | `true` | Whether items despawn at all |
| `despawn` | `6000` | Ticks before an item despawns (vanilla: 6000) |
| `enableDropSounds` | `true` | Play a sound when an item lands |
| `enableMaterialSensitiveFallSounds` | `true` | Use the step sound of the block below instead of `itemDropSound` |
| `itemDropSound` | `step.cloth` | Fallback landing sound |
| `itemFallSoundVolume` | `0.4` | Volume of the landing sound |
| `flatRendererItems` | Avaritia's cosmic items | Item registry names whose mod-provided 3D dropped model is laid flat; anything not listed keeps its own pose |
| `autoCentreFlatModels` | `true` | Measure where the visual centre of a flat model actually is and centre it on the drop shadow - covers NBT variants (each Thaumcraft wand rod) without a config entry per variant. `false` falls back to `flatModelCentre` and the renderer's own offset |
| `flatModelCentre` | empty | Manual override for that centring, `registryname x y` in blocks, applied in the card frame; only needed for an item the measurement gets wrong |
| `hideShadowForOffsetModels` | `false` | Hide the drop shadow of every item listed in `flatModelCentre` |
| `vanillaRendered` | empty | Item registry names (e.g. `minecraft:ender_pearl`) that should keep the vanilla pose |

### Config upgrades

`config/itemphysiclite.cfg` carries an internal `configVersion`. When a new version of the mod starts with an older
file, it is migrated automatically:

- options that no longer exist are removed,
- options added by the new version are written with their defaults,
- a default that changed in a way returning players would notice (e.g. the landing sound volume) is only adjusted when
  the stored value is still the old default - values you picked yourself are kept.

## Compatibility

- The mod is a **client-only mixin into `net.minecraft.client.renderer.entity.RenderItem`**. Other mods that inject
  into `RenderItem` keep working; the injections are additive, nothing is overwritten (except `shouldBob`, which
  returns `false` while the mod is enabled).
- **Items with a custom `IItemRenderer` for `ItemRenderType.ENTITY`** (3D dropped models) are rendered exactly as
  vanilla — the Forge hook runs before the vanilla 2D pass, so those items stay upright.
- **Tinkers' Construct** (the GTNH fork and the original 1.7.10 version) is handled: dropped tools are laid flat like
  any other item, and Tinkers' own dropped-tool renderer no longer bobs. The patch is only loaded when Tinkers'
  Construct is installed.
- **Items carried by another entity** (Mo' Creatures ants, item-carrying mobs) keep the vanilla pose on purpose, so a
  mob carrying an item does not get a card glued to its body.
- **Items in water/lava** still float the vanilla way — this mod does not change physics.
- **Non-full blocks** (snow layers, slabs, …) are not special-cased; the card can clip slightly. The full mod has
  per-block offsets for that.
- **Displayed items** (Thaumcraft pedestals, display blocks) keep the vanilla upright card: the flat pose is only
  applied to items that are moving or resting on the ground, which is the same rule ItemPhysic uses.
- Tested in game together with Beddium (`-j8`) and UniMixins (plus Tinkers' Construct 1.15.2-GTNH for the tool
  compatibility).

## Differences from ItemPhysic Legacy Unofficial

Kept: the dropped-item pose and pose animation, landing sounds, the despawn timer, and the Tinkers' Construct
flat-tool handling.

Left out on purpose:

- burn / float / explosion / undestroyable / sulfuric-acid / igniting lists, with their OreDictionary and fluid
  support and their Thaumcraft / Et Futurum / HBM defaults
- the pickup panel and custom throwing

## Debug / self-test

```bat
:: Creates a superflat creative world, drops a row of test items in front of the player and logs SELFTEST_READY
-Ditemphysiclite.selftest=true

:: Renders the same scene with the vanilla pose, for before/after screenshots
-Ditemphysiclite.selftest.vanilla=true

:: Only spawn one kind of item: stone / sword / enchanted / potion / arrows / diamond / flower / wand / avaritia
-Ditemphysiclite.selftest.scene=sword

:: Pick a Thaumcraft wand rod (wood / greatwood_staff / infinity / ...); the scene stops the camera above the item so
:: screen offsets map to blocks one to one
-Ditemphysiclite.selftest.rod=greatwood_staff

:: Spawn a Thaumcraft boss on the integrated server, kill it with the Infinity Sword and frame what it drops
:: (-Ditemphysiclite.selftest.boss=<class> picks another boss)
-Ditemphysiclite.selftest.scene=boss

:: Hide every drop shadow, so a frame can be differenced against one with the shadow
-Ditemphysiclite.selftest.hideShadow=true

:: Draw the drop shadows but not the items themselves: gives the shadow a flat model has to be centred on
-Ditemphysiclite.selftest.hideModel=true

:: Turn the runtime centring off, to compare against the previous behaviour
-Ditemphysiclite.selftest.autoCentre=false
```

## Building

```bat
cd path\to\ItemPhysicLiteLegacy
set JAVA_HOME=C:\Java\zulu-25
gradlew.bat build
```

The artifact is `build/libs/itemphysiclite-<git tag>.jar` (the version comes from the git tag, so tag before
building, e.g. `git tag v1.2.0`).

## License

GPL-3.0, the same licence as ItemPhysic-Legacy-Unofficial — see [LICENSE](LICENSE).

Credits / inspiration: CreativeMD's ItemPhysic and ItemPhysic Lite, and kotmatross28729's 1.7.10 legacy port.
The pose (flat card, yaw, tumble) follows the same approach as their implementations, but this is an independent
implementation: no code was copied out of, or decompiled from, either of them.
