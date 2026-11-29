# ItemPhysic Lite Legacy

[English](README.md) | **简体中文**

Minecraft **1.7.10 / Forge** 的掉落物物理「轻量版」。

被丢到地上的物品会**平躺**下来、飞行途中**翻滚**、落地后**静止**，不再像原版那样竖着悬浮、上下浮动。
姿势和原版 ItemPhysic 一致，这个模组只是把「渲染以外的部分」全部留下不做。

> 思路和 CreativeMD 的 [ItemPhysic Lite](https://modrinth.com/mod/itemphysic-lite) 一致：核心是**掉落物姿势**，
> 外加两个小的物品生命周期开关（落地音效、可配置的消失计时）。
> 完整版 [ItemPhysic](https://modrinth.com/mod/itemphysic)（1.7.10 移植版：
> [ItemPhysic Legacy Unofficial](https://github.com/kotmatross28729/ItemPhysic-Legacy-Unofficial)）还会做燃烧/浮水列表、
> 拾取面板、自定义投掷——这些**都没有**。

| 原版 | ItemPhysic Lite Legacy |
|---|---|
| ![原版：物品竖着悬浮](docs/before-vanilla.png) | ![轻量版：物品平躺在地](docs/after-lite.png) |

同一场景、同一机位：木剑、石头、药水、5 支箭、钻石、附魔钻石剑。

## 特性

- **平躺**：贴图卡片被旋转到地面上、对准物品实体，和 ItemPhysic 的做法一致
- **空中翻滚**：飞行中的物品绕水平轴旋转，转速跟随帧时间；一落地立刻回到平躺
- **不悬浮**：取消原版的上下浮动（`shouldBob`）和面向摄像机的广告牌旋转
- **堆叠**：保留原版 1/2/3/4/5 份的分档，多出来的份数向上叠成一小摞卡片
- **3D 方块物品**：保持直立、落在地面上，并跟随物品的 yaw / 翻滚
- **其它模组的 3D 模型**：只有 `flatRendererItems` 列表里的物品（默认是 Avaritia 的宇宙物品）会套用平躺姿势，
  其余物品保持它自己渲染器的姿势——这样带环绕特效的模组（神秘等）不会被我们改坏
- **按模型逐个居中**：不以轴心建模的模型（神秘 4 的法杖是「从一端建模」）会在运行时离屏量测一次，再挪到它的
  落地阴影上；量测按「物品 + NBT 变体」缓存，所以每种杖杆都各自落在自己的阴影上
- **模组自己展示的掉落物保持它的画法**：神秘 4 的特殊掉落（邪术守卫首领掉的元始珍珠）有自己的一圈爆发特效，并把物品
  交给它自己的渲染器——这类保持原版的悬浮卡片，而不是被压到特效下面平躺；你自己丢出的元始珍珠仍是普通掉落物，照样平躺
- **Avaritia Expanded 的不朽掉落光效**：平躺星芒替代它自己那颗爆发，颜色也直接取它的配置——`02_immortalItemGlow` 开关、
  `03_immortalItemGlowColor` 选 `rainbow`（默认）或 `#RRGGBB`、写 `off` 则隐藏；和模组原版一样用叠加混合，所以红色光
  在草地上会显得偏暖
- **原版渲染原封不动**：姿势是注入进 `RenderItem` 的，所以贴图集绑定、物品染色、附魔光效、多 pass 物品、
  方块物品缩放、Forge `IItemRenderer` 钩子全都照常工作
- **落地音效**：物品落地时播放所踩方块的脚步声（可配置），雪层、台阶这类半格方块也会用它们自己的脚步声；只有真正下落过才响，且每次落地只响一次，弹跳的物品不会反复触发
- **可配置的消失计时**：不再是原版固定的 6000 tick（可改、可关）
- **匠魂（Tinkers' Construct）**：掉落的工具也会放平（GTNH 版和原版 1.7.10 版都适用）

平躺的神秘 4 长杖：模型是运行时量出来的，所以「从一端建模」的模型也能落在自己的阴影上，每一种杖杆都一样。

![平躺的神秘长杖，阴影落在模型正中](docs/wand-shadow.png)

## 刻意不做的事

| | ItemPhysic（完整版 / Legacy Unofficial） | 本模组 |
|---|---|---|
| 物品平躺 / 翻滚 | ✅ | ✅ |
| 落地音效、消失计时 | ✅ | ✅ |
| 液体中漂浮 / 下沉、燃烧、爆炸抗性、物品列表、硫酸抗性 | ✅ | ❌ 保持原版行为 |
| 拾取面板、自定义投掷 | ✅ | ❌ 不做 |
| 服务端参与 | ✅ | 只有消失计时需要 |
| 运行时依赖 | UniMixins / CreativeCore | **UniMixins** |
| 实现方式 | Mixin + coremod | 注入 `RenderItem`、`ForgeHooksClient`、`EntityItem` 的 mixin |

## 安装

1. Minecraft 1.7.10 + Forge 10.13.4.1614
2. `mods/` 里要有 **UniMixins**——本模组把它声明为必需依赖
3. 从 [Releases](https://github.com/Omgise/ItemPhysicLiteLegacy/releases) 下载 `itemphysiclite-v1.2.0.jar`，丢进 `mods/`
4. 完成。服务器只有在想让消失计时也在服务端生效时才需要装；视觉部分全是客户端

## 配置

首次启动会生成 `config/itemphysiclite.cfg`：

| 项 | 默认 | 说明 |
|---|---|---|
| `enabled` | `true` | 关掉即恢复原版姿势，方便对比与排查 |
| `rotationSpeed` | `1.0` | 翻滚动画的速度倍率；`0` 表示完全不翻滚 |
| `enableItemDespawn` | `true` | 是否允许物品消失 |
| `despawn` | `6000` | 物品消失所需的 tick 数（原版 6000） |
| `enableDropSounds` | `true` | 落地时是否播放音效 |
| `enableMaterialSensitiveFallSounds` | `true` | 用脚下方块的脚步声代替 `itemDropSound` |
| `itemDropSound` | `step.cloth` | 兜底的落地音效 |
| `itemFallSoundVolume` | `0.4` | 落地音效音量 |
| `flatRendererItems` | Avaritia 宇宙物品 | 列表内的物品（模组自带 3D 掉落物模型）会平躺；不在列表里的保持它自己渲染器的姿势 |
| `autoCentreFlatModels` | `true` | 运行时量测平躺模型的视觉中心并把它对到落地阴影上——像神秘法杖这种「长度随 NBT 变」的模型，不用为每种杖杆写配置。`false` 时退回 `flatModelCentre` 与渲染器自带的偏移 |
| `flatModelCentre` | 空 | 上面那个居中的手动覆盖，格式 `注册名 x y`（格，卡片系）；只有量测把某个物品量错时才需要 |
| `hideShadowForOffsetModels` | `false` | 隐藏 `flatModelCentre` 里列出的物品的落地阴影 |
| `vanillaRendered` | 空 | 物品注册名列表（如 `minecraft:ender_pearl`），列表内的物品保持原版姿势 |

### 配置升级

`config/itemphysiclite.cfg` 里带一个内部字段 `configVersion`。新版本模组读到旧配置文件时会自动迁移：

- 已经不存在的选项会被删掉；
- 新版本新增的选项会按默认值写入；
- 如果某个默认值变了（比如落地音量开发过程中在 0.4 / 0.8 之间来回调过），只有在文件里仍是旧默认值时才跟着改，
  你自己手工改过的值会保留。

## 兼容性

- 本模组是**只作用于客户端的 `net.minecraft.client.renderer.entity.RenderItem` mixin**。其它注入 `RenderItem`
  的模组照常工作：注入是叠加的，除了 `shouldBob`（模组启用时返回 `false`）以外没有覆盖任何方法。
- **带 `ItemRenderType.ENTITY` 自定义 `IItemRenderer` 的物品**（3D 掉落模型）完全按原版渲染：Forge 钩子先于原版
  2D 绘制执行，这些物品保持直立。**匠魂（Tinkers' Construct，含 GTNH 版）**掉落的工具也会像其他物品一样放平，
  匠魂自带的掉落物渲染器也不再上下浮动；这个补丁只在装了匠魂时才会加载。
- **被其它实体驮着的物品**（比如 Mo' Creatures 的蚂蚁）故意保持原版姿势，避免把卡片贴在怪物身上。
- **水里/岩浆里的物品**仍按原版物理漂浮——本模组不改物理。
- **非整格方块**（雪层、台阶等）没有做特殊偏移，卡片可能略微穿插；完整版有逐方块偏移。
- **展示用的物品**（神秘时代基座、展示方块等）保持原版直立卡片：平躺姿势只对「在移动」或「已落地」的物品生效，
  和 ItemPhysic 用的是同一条规则。
- 已在游戏内与 Beddium（`-j8`）、UniMixins 一起实测过（匠魂兼容另外用 Tinkers' Construct 1.15.2-GTNH 实测）。

## 与 ItemPhysic Legacy Unofficial 的差异

保留：掉落物的姿势与姿势动画、落地音效、消失计时、匠魂工具的平躺处理。

刻意不做：

- 燃烧 / 浮水 / 爆炸 / 不可摧毁 / 硫酸抗性 / 点燃物品列表，以及这些列表的 OreDictionary、流体支持和
  Thaumcraft / Et Futurum / HBM 默认内容
- 拾取面板、投掷力度
- Thaumcraft 基座、Mo' Creatures 蚂蚁这几个专门的特殊处理（见上）

## 调试 / 自测

```bat
:: 生成一个超平坦创造世界，在玩家面前摆一排测试物品，日志打出 SELFTEST_READY
-Ditemphysiclite.selftest=true

:: 同一场景改用原版姿势，用于前后对比截图
-Ditemphysiclite.selftest.vanilla=true

:: 只生成一种物品：stone / sword / enchanted / potion / arrows / diamond / flower / wand / avaritia
-Ditemphysiclite.selftest.scene=sword

:: 指定神秘杖杆（wood / greatwood_staff / infinity / ...）；wand 场景会把相机钉在物品正上方，屏幕位移与格 1:1
-Ditemphysiclite.selftest.rod=greatwood_staff

:: 在整合服务端召唤一个神秘 boss，用无尽之剑一剑砍死，并把镜头拉到它的掉落物上（-D...boss=<类名> 可换 boss）
-Ditemphysiclite.selftest.scene=boss

:: 隐藏所有落地阴影，便于与「有阴影」的帧做差
-Ditemphysiclite.selftest.hideShadow=true

:: 只画落地阴影、不画物品本身：这就是平躺模型应该对上的那个参照点
-Ditemphysiclite.selftest.hideModel=true

:: 关掉运行时量测，和旧行为对比
-Ditemphysiclite.selftest.autoCentre=false
```

## 构建

```bat
cd path\to\ItemPhysicLiteLegacy
set JAVA_HOME=C:\Java\zulu-25
gradlew.bat build
```

产物为 `build/libs/itemphysiclite-<git tag>.jar`（版本号取自 git tag，所以打包前先 `git tag v1.2.0`）。

## 许可

GPL-3.0，与 ItemPhysic-Legacy-Unofficial 相同——见 [LICENSE](LICENSE)。

致谢 / 灵感来源：CreativeMD 的 ItemPhysic 与 ItemPhysic Lite，以及 kotmatross28729 的 1.7.10 移植版。
姿势（平躺卡片、yaw、翻滚）沿用了它们的做法，但本模组是独立实现：没有复制、也没有反编译它们的代码。
