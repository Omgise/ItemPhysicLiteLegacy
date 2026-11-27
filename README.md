# ItemPhysic Lite Legacy

Minecraft **1.7.10** / Forge 的掉落物物理「轻量版」：被丢出去的物品会**平躺在地面上**、在空中**翻滚**、落地后**静止**，不再像原版那样竖着悬浮、上下浮动。

> 思路和 CreativeMD 的 [ItemPhysic Lite](https://modrinth.com/mod/itemphysic-lite) 一致：**只改渲染姿势，不改服务端物理**。
> 完整版 [ItemPhysic](https://modrinth.com/mod/itemphysic)（1.7.10 的 [Legacy Unofficial](https://github.com/kotmatross28729/ItemPhysic-Legacy-Unofficial)）里的燃烧/浮水/拾取面板/物品列表/配置界面，这个模组**都没有**——这也是它「轻」的原因。

| 原版 | ItemPhysic Lite Legacy |
|---|---|
| ![](docs/before-vanilla.png) | ![](docs/after-lite.png) |

（同一场景、同一机位：木剑、石头、药水、5 支箭、钻石、附魔钻石剑。左边原版全部竖着悬浮，右边全部平躺在地。）

## 特性

- **平躺**：2D 物品按 0.5×0.5 的卡片平铺在地面上，卡片中心对准物品实体，底面贴地
- **翻滚**：物品在空中时按速度翻滚并自转，落地后平滑转正、停止
- **不悬浮**：去掉原版的上下浮动（`shouldBob`）与面向玩家的广告牌旋转
- **堆叠**：仍按原版数量分档（1/2/3/4/5 份），多份时卡片向上叠成一摞
- **3D 方块物品**：保持直立，落到地面上而不是悬空，随物品朝向旋转
- **附魔光效 / 多 pass 物品 / 方块纹理物品**：沿用原版渲染细节（UV、染色、glint、贴图集）逐项复刻
- **自定义 ENTITY 渲染器**（匠魂工具之类的 3D 模型）自动交回原版渲染，不会变形

## 不做什么（与完整版的区别）

| | ItemPhysic（完整版 / Legacy Unofficial） | 本模组 |
|---|---|---|
| 掉落物平躺 / 翻滚 | ✅ | ✅ |
| 浮水、沉水、燃烧、爆炸抗性、物品列表 | ✅ | ❌ 保持原版 |
| 拾取面板、耐久、消失时间…… | ✅ | ❌ 保持原版 |
| 服务端参与 | ✅ | ❌ 纯客户端 |
| 运行时依赖 | UniMixins / CreativeCore | **无** |
| 实现方式 | Mixin + coremod | 替换 `RenderManager` 里的 `EntityItem` 渲染器 |

## 安装

1. Minecraft 1.7.10 + Forge 10.13.4.1614
2. 下载 [Releases](https://github.com/Omgise/ItemPhysicLiteLegacy/releases) 里的 `itemphysiclite-v1.0.0.jar`，丢进 `mods/`
3. 进游戏即可。**服务器不用装**（装了也不会做事）

## 配置

首次启动生成 `config/itemphysiclite.cfg`：

| 项 | 默认 | 说明 |
|---|---|---|
| `enabled` | `true` | 关掉即恢复原版渲染，方便对比/排查 |
| `rotationSpeed` | `1.0` | 翻滚/自转速度倍率，`0` 表示物品永远静止摆放 |
| `restOffset` | `-0.12` | 卡片相对物品实体原点的垂直偏移。物品实体的 `posY` 在 0.25 高碰撞箱的中心，`-0.12` 正好贴地 |
| `vanillaRendered` | 空 | 物品注册名列表（如 `minecraft:ender_pearl`），列表内的物品改用原版渲染 |

## 兼容性

- **零字节码改动**：没有 Mixin、没有 coremod，不在类加载期做任何事。只在 `postInit` 用 Forge 官方的
  `RenderingRegistry.registerEntityRenderingHandler(EntityItem.class, …)` 把掉落物渲染器换掉。
- 因此和其它**同样替换 `EntityItem` 渲染器**的模组是「后加载者生效」的关系；和只注入 `RenderItem` 的模组互不干扰
  （本模组根本不走 `RenderItem`）。
- 和 Beddium（`-j8`）、UniMixins 一起在测试实例里实机验证过。
- **已知限制**：水里/岩浆里的物品仍按原版物理漂浮（本模组不改物理）；雪层、台阶这类非整格地面上的物品可能略微
  穿插，可用 `restOffset` 微调。

## 调试自测

```bat
:: 自动开一个超平坦创造世界、在玩家面前摆一排物品，日志打出 SELFTEST_READY 后停住
-Ditemphysiclite.selftest=true

:: 同一个场景改用原版渲染器，用于截图对比
-Ditemphysiclite.selftest.vanilla=true

:: 只生成某一种物品：stone / sword / enchanted / potion / arrows / diamond / flower
-Ditemphysiclite.selftest.scene=sword

:: 把初始朝向固定为 0，方便比较截图
-Ditemphysiclite.selftest.spin0=true
```

## 构建

```bat
cd /d D:\mcdev\forge\ItemPhysicLiteLegacy
set JAVA_HOME=C:\Java\zulu-25
gradlew.bat build
```

产物：`build/libs/itemphysiclite-<git tag>.jar`（版本号来自 git tag，打包前先 `git tag v1.0.0`）。

## 许可

GPL-3.0（与 ItemPhysic-Legacy-Unofficial 相同），见 [LICENSE](LICENSE)。

灵感来源：CreativeMD 的 ItemPhysic / ItemPhysic Lite，以及 kotmatross28729 的 1.7.10 Legacy 移植版。
本模组是独立实现：没有包含、也没有反编译后复制这两者的代码。
