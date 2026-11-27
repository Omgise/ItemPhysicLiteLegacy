# ItemPhysic Lite Legacy

[English](README.md) | **简体中文**

Minecraft **1.7.10 / Forge** 的掉落物物理「轻量版」——一个纯客户端视觉模组。

被丢到地上的物品会**平躺**下来、飞行途中**翻滚**、落地后**静止**，而不是像原版那样竖着悬浮、上下浮动。

> 思路和 CreativeMD 的 [ItemPhysic Lite](https://modrinth.com/mod/itemphysic-lite) 一致：**只改渲染姿势，绝不碰服务端物品实体**。
> 完整版 [ItemPhysic](https://modrinth.com/mod/itemphysic)（1.7.10 移植版：
> [ItemPhysic Legacy Unofficial](https://github.com/kotmatross28729/ItemPhysic-Legacy-Unofficial)）在它之外做的那些事——
> 燃烧、浮水、拾取面板、物品列表、配置界面——这里**故意都没有**。这正是它「轻」的原因。

| 原版 | ItemPhysic Lite Legacy |
|---|---|
| ![原版：物品竖着悬浮](docs/before-vanilla.png) | ![轻量版：物品平躺在地](docs/after-lite.png) |

同一场景、同一机位：木剑、石头、药水、5 支箭、钻石、附魔钻石剑。

## 特性

- **平躺**：2D 物品变成 0.5×0.5 的卡片铺在地面上，中心对准物品实体，底面贴着方块表面
- **空中翻滚**：飞行中的物品按速度翻转、自转，落地后平滑转正并停下
- **不悬浮**：去掉原版的上下浮动（`shouldBob`）和面向摄像机的广告牌旋转
- **堆叠**：保留原版 1/2/3/4/5 份的分档，多出来的份数向上叠成一小摞卡片
- **3D 方块物品**：保持直立，落在地面上而不是悬空，并跟随物品朝向旋转
- **保留原版渲染细节**：附魔光效、多 pass 物品（药水）、方块贴图集物品、物品染色与 UV 都是逐项复刻，而不是近似
- **自定义 `IItemRenderer`**（匠魂工具等 3D 模型）会原样交回原版渲染器

## 刻意不做的事

| | ItemPhysic（完整版 / Legacy Unofficial） | 本模组 |
|---|---|---|
| 物品平躺 / 翻滚 | ✅ | ✅ |
| 液体中漂浮 / 下沉、燃烧、爆炸抗性、物品列表 | ✅ | ❌ 保持原版行为 |
| 拾取面板、耐久、消失计时…… | ✅ | ❌ 保持原版行为 |
| 服务端参与 | ✅ | ❌ 纯客户端 |
| 运行时依赖 | UniMixins / CreativeCore | **无** |
| 实现方式 | Mixin + coremod | 替换 `RenderManager` 中的 `EntityItem` 渲染器 |

## 安装

1. Minecraft 1.7.10 + Forge 10.13.4.1614
2. 从 [Releases](https://github.com/Omgise/ItemPhysicLiteLegacy/releases) 下载 `itemphysiclite-v1.0.0.jar`，丢进 `mods/`
3. 完成。**服务器不需要装**（装了也无害——它什么也不做）

## 配置

首次启动会生成 `config/itemphysiclite.cfg`：

| 项 | 默认 | 说明 |
|---|---|---|
| `enabled` | `true` | 关掉即恢复原版渲染，方便对比与排查 |
| `rotationSpeed` | `1.0` | 自转/翻滚动画的速度倍率；`0` 表示所有物品定格在静止姿态 |
| `restOffset` | `-0.12` | 卡片相对实体原点的垂直偏移。物品实体的 `posY` 在 0.25 高碰撞箱的中心，所以 `-0.12` 正好把卡片放到地面上 |
| `vanillaRendered` | 空 | 物品注册名列表（如 `minecraft:ender_pearl`），列表内的物品保持原版外观 |

## 兼容性

- **完全零字节码改动**：没有 Mixin、没有 coremod，类加载期不做任何事。掉落物渲染器是在 `postInit` 里通过 Forge
  自带的 `RenderingRegistry.registerEntityRenderingHandler(EntityItem.class, …)` 替换的。
- 因此它不会和注入 `RenderItem` 的模组打架（本模组根本不走 `RenderItem`）。与同样替换 `EntityItem` 渲染器的模组
  并存时，后加载的那个生效。
- 已在游戏内与 Beddium（`-j8`）、UniMixins 一起实测过。
- **已知限制**：水里/岩浆里的物品仍按原版物理漂浮（本模组不改物理）；雪层、台阶这类非整格方块上的物品可能略微
  穿插，介意的话可以调 `restOffset`。

## 调试 / 自测

```bat
:: 生成一个超平坦创造世界，在玩家面前摆一排测试物品，日志打出 SELFTEST_READY
-Ditemphysiclite.selftest=true

:: 同一场景改用原版渲染器，用于前后对比截图
-Ditemphysiclite.selftest.vanilla=true

:: 只生成一种物品：stone / sword / enchanted / potion / arrows / diamond / flower
-Ditemphysiclite.selftest.scene=sword

:: 把初始静止角度固定为 0，便于多次截图对比
-Ditemphysiclite.selftest.spin0=true
```

## 构建

```bat
cd path\to\ItemPhysicLiteLegacy
set JAVA_HOME=C:\Java\zulu-25
gradlew.bat build
```

产物为 `build/libs/itemphysiclite-<git tag>.jar`（版本号取自 git tag，所以打包前先 `git tag v1.0.0`）。

## 许可

GPL-3.0，与 ItemPhysic-Legacy-Unofficial 相同——见 [LICENSE](LICENSE)。

致谢 / 灵感来源：CreativeMD 的 ItemPhysic 与 ItemPhysic Lite，以及 kotmatross28729 的 1.7.10 移植版。
本模组是独立实现：不包含、也没有从这两者反编译复制任何代码。
