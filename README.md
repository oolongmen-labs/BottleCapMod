# Bottle Cap Mod（瓶盖模组）

Minecraft **1.20.1** / Fabric。瓶盖是一种可弹射、可合成、可收藏的小玩意儿，也是本模组的"货币级"通用材料；
月光宝盒用来装瓶盖，场地地形用来摆课本、练习册和笔袋。

本文件只做门面：一览、文档索引、配置入口和更新记录。细节（含全部命令）按主题拆在 `docs/` 下。

## 内容一览

| 主题 | 一句话 | 细节 |
| --- | --- | --- |
| 瓶盖 | 23 个等级，塑料 0 → 下界合金 22，每个有独立的耐久/伤害/反弹/质量 | `docs/CAPS.md` |
| 制作台 | 装模具 + 一份原料压出 2～8 枚；无 GUI，全靠右键与漏斗 | `docs/CAPS.md` 4 |
| 弹射 | 准星指空气时蓄力弹射，撞后方块扣耐久 | `docs/CAPS.md` 2 |
| 放置 | 准星指方块时右键放到该格地面 | `docs/CAPS.md` 2 |
| 月光宝盒 | 23 个等级，初始 9 格、每次 +9、上限 63，能装"自身等级 + 2"以内的瓶盖 | `docs/BOX.md` |
| 场地地形 | 一格叠加多个零件（课本/练习册/笔袋/月光宝盒），碰撞按点击位置 | `docs/TERRAIN.md` |
| 钢云兼容 | 向政府柜台注册白名单来源并逐种补价，等级 ≤ 8 可交易 | `docs/TRADE.md` |

## 文档索引

| 文档 | 用途 | 什么时候看 |
| --- | --- | --- |
| `README.md` | 内容一览、文档索引、配置示例、更新记录 | 第一次进仓库 |
| `docs/CAPS.md` | 材质表（23 级全数值）、放置/弹射分界、制作台、来源 NBT | 改数值、加材质、查配方 |
| `docs/BOX.md` | 月光宝盒容量、界面、NBT、扩容配方 | 改盒子手感或存储 |
| `docs/TERRAIN.md` | 场地地形零件、放置规则、锚点、渲染 | 改地形摆放或渲染 |
| `docs/TRADE.md` | 与钢云纪元的白名单/物价表对接、定价表、验收命令 | 动兼容代码、调价 |
| `docs/BUILD.md` | 构建环境、自检开关、常见坑 | 构建失败、配环境 |
| `docs/TESTING.md` | 必须真人客户端验证的清单（带服务端等效命令） | 并 main 前、发版前 |
| `docs/COMMANDS.md` | 全部命令的权威清单：参数范围、失败提示、返回值、等价按键 | 要用命令验收、加改命令 |
| `docs/STATUS.md` | 链路状态（产物→服务→消费端）+ 实机清单 P0/P1/P2 + 实测记录 | 开发中途对进度、并 main 前挑要测的项 |
| `docs/VERSIONING.md` | 版本号规则、递增时机、发版清单 | 改版本号、发版 |
| `docs/CHANGELOG_ARCHIVE.md` | 更新记录超出 20 条后的归档 | 查已归档的历史条目 |

**维护约定**：一个主题一个文档，不再新开"临时说明.md"；文档与代码同一次提交；**每次代码或功能改动必须在「更新记录」写一条**，并同步受影响文档的对应章节（配置键、兼容口径、接口说明、命令）。`docs/STATUS.md` 的状态列与更新记录同等地位，改动后必须一起动。

- **更新记录固定在文档末尾**（当前在「许可」之后），不再插在正文中间；新条目加在最上面，按周次/日期倒序。
- 更新记录只保留**最近 20 条**，多出的整段移到 `docs/CHANGELOG_ARCHIVE.md`（按年份分段）；当前 13 条，归档位已建（`docs/CHANGELOG_ARCHIVE.md`），暂无归档。

## 命令

全部命令（6 条，含参数范围、失败提示、返回值与等价按键）见 **`docs/COMMANDS.md`**。速记：根命令 `/bottlecap`，下分 `box`（open / dump / put / take / moveall）与 `cap info`。

服务端自检四个开关见 `docs/BUILD.md` 3。

## 配置

首次启动在 `config/bottlecapmod.json` 生成模板，改完重启生效，数值越界自动夹到合法范围。

```json
{
  "government_trade": {
    "max_cap_level": 8,
    "prices": {
      "plastic": 4, "cork": 1, "gold": 20, "aluminum": 1,
      "tin": 5, "zinc": 5, "copper": 9, "silver": 11, "resin": 1
    }
  },
  "moonlight_box": {
    "default_capacity": 9,
    "capacity_step": 9,
    "max_capacity": 63,
    "store_head_room": 2
  },
  "bottle_cap_press": {
    "craft_ticks": 20,
    "mold_tiers": 3,
    "mold_wear_chance": 0.125,
    "output_offset_step": 0.3
  },
  "throw": {
    "full_charge_distance": 5.0,
    "distance_loss_per_level": 0.03
  },
  "friction": {
    "default": 1.0,
    "air": 0.1,
    "blocks": {
      "minecraft:blue_ice": 0.3, "minecraft:frosted_ice": 0.4,
      "minecraft:packed_ice": 0.45, "minecraft:ice": 0.5,
      "minecraft:water": 0.7, "minecraft:gravel": 1.2,
      "minecraft:sand": 1.2, "minecraft:hay_block": 1.4,
      "minecraft:soul_sand": 1.6, "minecraft:honey_block": 1.8,
      "minecraft:slime_block": 2.0
    }
  }
}
```

- `government_trade.*`：白名单等级上限与政府卖价（0 = 不交易），详见 `docs/TRADE.md`；
- `moonlight_box.*`：盒子容量与可存等级跨度，详见 `docs/BOX.md`；
- `bottle_cap_press.*`：每枚 tick 数、模具档数、掉档概率、无容器时的摆放步长，详见 `docs/CAPS.md` 4；
- `throw.full_charge_distance`：满蓄力在正常方块上的水平距离（默认 5 格），阻尼系数由它反解；
- `throw.distance_loss_per_level`：每高一级缩短的比例（默认 0.03，即每级 −3%，0～0.2），详见 `docs/CAPS.md` 2.4；
- `friction.*`：方块摩擦倍率（1.0 正常、0.1 空气、2.0 粘液块），详见 `docs/CAPS.md` 2.1；也可用 `BottleCapApi.setBlockFriction` 在运行时注册；
- 配置版本号 `config_version` 随结构变化递增，旧配置启动时自动补齐缺失段。

**有意保留为硬编码的部分**：`CapMaterial` 的耐久/伤害/反弹保留率/反弹次数（战斗平衡）、`massGrams`/`capsPerUnit`（配方换算）、
`TerrainType` 的零件尺寸（几何）、`BottleCapEntityRenderer` 的长宽高/倾角（美术）。这几类不开放配置，避免整合包改坏碰撞与手感。

## 模组接口

`com.oolongmen.bottlecapmod.api.BottleCapApi`：

```java
boolean isBottleCap(ItemStack stack);     // 是否本模组的瓶盖
int levelOf(ItemStack stack);             // 等级（0 基），非瓶盖返回 -1
int maxGovernmentTradeLevel();            // 当前配置的政府交易上限
boolean isGovernmentTradeable(ItemStack); // 是瓶盖 && 等级 ≤ 上限
```

其它模组做兼容判定时直接调 `BottleCapApi.isGovernmentTradeable(stack)`，复用同一套口径。

## 版本兼容原则

**Fabric Loader 尽可能支持低版本**：默认按当前 1.20.1 能跑的最低 loader 定下界，让老整合包不必为了本模组升级整个加载器；**但如果的确有需求，也可以支持高版本**（比如某次改动必须用到新 loader 的 API 或新 Fabric API 版本才能实现），此时才把 `loader_version` 与 `fabric.mod.json` 的 `depends` 一起抬上去，并在「更新记录」写明是哪条需求抬的。

当前下界是 **`fabricloader >= 0.16.10`**：与钢云纪元、彩虹市三个仓库统一到同一口径，整合包只需要一个 loader 版本就能同时装齐三个模组。
Fabric API 仍是 `0.92.2+1.20.1`（它自己只要求 loader ≥ 0.15.6，本模组不再靠它压低下界）；往下再把 loader 降到 0.15.x 已经没有意义，只会让三个仓库的安装门槛重新分裂。

## 构建

```bash
./gradlew build        # 产物 build/libs/bottlecapmod-1.0.0.jar
./gradlew runServer
```

Gradle / Loom 需 **JDK 25** 运行，产物是 **Java 17** 字节码；模组声明 `fabricloader >= 0.16.10`。
离线构建、锁文件、`runClient` 资源下载等坑见 `docs/BUILD.md`。

**`build/libs/bottlecapmod-1.0.0.jar` 直接入库**：`.gitignore` 只忽略编译中间件与 `*-sources.jar`，`build/libs/*.jar` 会被跟踪，改完代码构建一次并提交，GitHub 上随时能下到最新 jar。

## 开发分支约定

- 所有改动**直接提交并推送到 `main`**，不新建 `feat/weekN` 分支、不开 PR；
- 历史周分支（`feat/week1`、`feat/week2`）只作存档保留，不再追加提交。

## 许可

MIT，见 `LICENSE`。可以自由使用、修改、分发，包括商用，保留版权与许可声明即可。

## 更新记录

### 2026-12-20（主手剑伤计入瓶盖伤害）

- 新增：**主手剑的攻击伤害按 1/4 折进瓶盖伤害**。伤害 = 材质基准伤害 × 速度系数 + 主手剑攻击伤害 × 0.25（铁剑 +1.5、钻石剑 +1.75）。相对速度与材质系数照旧相乘，所以低级瓶盖终于能打出看得见的伤害，高级瓶盖 + 好剑仍更强。
- 加成在弹射那一刻算好写进实体（NBT `SwordBonus`），飞行中换手不影响；`settle()` 与"剑弹射"标记一起清零；副手剑只解锁"剑弹射"，不再叠加成。
- `phystest plastic-pig` 改为持铁剑：塑料瓶盖打猪 10.0 → 8.089，伤害 1.911（0.41 基础 + 1.5 剑伤），从"看不见"变成约 0.96 颗心。
- 文档：`docs/CAPS.md` 2.3 伤害公式与验收、`docs/STATUS.md` 新增一行。

### 2026-12-20（蓄力条在任何模式都显示 + 命中伤害量化自检）

- 修：**创造 / 旁观模式看不到蓄力条**。原来只挂在 `Gui#renderExperienceBar` 上，而原版只在 `gameMode.hasExperience()`（即生存）时才调它；现在另在 `Gui#render` 末尾补画一次，两种模式位置一致、互相不重复。
- 新增自检 `phystest plastic-pig`：塑料瓶盖剑弹射打猪，实测 10.0 → 9.589，伤害 0.411 点（0.21 颗心）。结论是伤害逻辑正常，只是塑料基础伤害 0.50 乘速度系数后太小，血条上几乎看不出；空手弹射按设计就是 0。
- 文档：`docs/STATUS.md` 蓄力条与命中伤害两行补实测。

### 2026-12-20（修「放在地面上时弹射距离太短」）

- 贴地滑行时**不再每 tick 施加重力**：瓶盖只有 0.1 格高，重力会让它沉进地面方块，下一 tick 水平移动就撞上相邻方块的侧面被当成撞墙、当场停住——这是实机"点上半部分只飞 2 格甚至原地不动"的根因。现在贴地时竖直速度钉 0，并用向下 `clip` 把高度固定在方块顶面上方。
- 无抬升情形（点上半部分）的距离预算改成 `base = v0 / (D + v0)`：纯等比衰减下位移和是 `v0(1−base)/base`，原来的 `v0 / D` 少算了 `v0` 那一截（约 1.15 格）。有抬升的 0.532 补偿系数不变。
- 新增自检断言 `phystest grounded-reach`：贴地与抬升两种点法的满蓄力距离都要落在 `throw.full_charge_distance` 的 ±15% 内，回归会直接报 FAIL。现测：贴地 4.776 格、抬升 4.859 格（目标 5）。
- 顺带数值微调（贴地不再下沉后的实测）：草方块点中部 4.889 → 4.859、冰 8.350 → 8.231、空蓄力 1.442 → 1.435、塑料 4.889 → 4.859、铜 3.783 → 3.766、金 4.556 → 4.530；点下沿 11.494、粘液块 1.034、空中段 17.779 不变。
- 文档：`docs/CAPS.md` 力学段补两档公式与贴地处理、实测表换成 8 个场景；`docs/STATUS.md` 增一行状态。

### 2026-12-16（「永存」改诅咒 + 与钢云：生存共享）

- 「永存」改为**诅咒魔咒**：砂轮洗不掉，修物品不会再顺手把魔咒清掉；宝藏、单级、代价 25～75、不吃鞘翅这些不变。
- 「永存」改为与钢云纪元：生存**共享**的魔咒，注册名固定 `bottlecapmod:everlasting`。同时安装时由钢云注册（本模组看模组表直接跳过，不看加载顺序），只装本模组时仍由本模组注册；id 相同，换加载方后物品上的魔咒与锁定状态原样保留。
- 钢云在场时本模组的 `ItemStackHurtMixin` / `ItemStackLockMixin` 全部让位，锁定逻辑只由钢云执行，说明行不会重复。
- 验证：`phystest everlasting` 仍全绿；用只声明 `steelcloud-survival` 的 stub 模组起服，日志确认"skipping registration"且不崩。
- 文档：`docs/CAPS.md` 新增 2.8.1 共享约定，`docs/STATUS.md` 增一行与三条实机项。

### 2026-12-16（自定义宝藏魔咒「永存」）

- 新增魔咒 `bottlecapmod:everlasting`「永存」：宝藏、单级，稀有度/分类/经验代价（25～75）与「经验修补」一致，可附任何有耐久可附魔的物品（鞘翅除外），附魔台刷不出（同原版宝藏）。
- 触发：耐久本来会打光时拦下，耐久钉在 1 点、物品不销毁，并写入 NBT `EverlastingLocked` 进入锁定。
- 锁定期间完全不能用：属性加成为空（武器变空手、盔甲不加护甲）、挖掘速度按手算、右键使用/放置/拉弓全部失效；耐久条变灰、tooltip 多一行提示。
- 解锁：耐久恢复到总量 1/3（向上取整）自动解除，靠经验修补/铁砧/砂轮修上去。
- 带「永存」的瓶盖锁定后仍可普通弹射，但持剑也只按空手弹射（无伤害）。
- 自检新增 `everlasting`：可附魔、不碎、锁定、钉在 1 点、无属性、手速、禁武器、修复后解锁，全项 OK；语言键各 115。
- 文档：`docs/CAPS.md` 新增 2.8，`docs/STATUS.md` 补一行与两条实机项。

### 2026-12-16（瓶盖可附魔耐久与经验修补，确认耐久口径）

- 瓶盖是单堆叠 + 有耐久的物品，新增显式 `isEnchantable()`（附魔能力值 12，此前已设），**「耐久」「经验修补」都能正常附**：前者在 `ItemStack#hurt` 内部按概率免伤（弹射者离线时也生效），后者在背包里按原版规则吃经验。
- 自检新增 `enchant`：可附魔判定为真；同一枚下界合金盖连扣 200 次，裸装掉 200 点、耐久 III 约 42 点。
- 确认并写进文档：各材质耐久本来就不同（塑料 32 → 下界合金 512），且**只有剑弹射真正造成伤害时才扣 1 点**（撞方块/反弹/滑行/放置都不扣）。
- 顺手修：标靶自检改为同时看红石强度和方块 tick（自检整段跑在同一个服务器 tick 里，标靶的红石由它自己的 tick 结算）。
- 文档：`docs/CAPS.md` 新增 2.7，`docs/STATUS.md` 补两行与一条实机项。

### 2026-12-16（具备原版投掷物性质：标靶、钟、蜡烛、TNT…）

- **实体基类换成 `Projectile`**：这样方块的 `onProjectileHit` 系列钩子可以直接走原版逻辑，代价只有一行 `super` 改动。
- 现在瓶盖能：激活标靶（强度随命中位置）、撞响钟、点燃蜡烛与营火、引爆 TNT、打掉紫颂花，以及避雷针/紫水晶/大垂滴叶/滴水石各自的原版反应。
- 撞方块时补发 `PROJECTILE_LAND`（发射时 `Projectile#tick` 自带 `PROJECTILE_SHOOT`），幽匿感测体能收到振动。
- 反弹、摩擦滑行、伤害、归属、忠诚全部不变；压力板与绊线本来就按实体包围盒判定，不需要额外代码。
- 自检新增 `target-block`（命中标靶得到红石强度 3），`boxtest` 失败 0 项。
- 文档：`docs/CAPS.md` 新增 2.6，`docs/STATUS.md` 补一行与一条实机项。

### 2026-12-15（忠诚魔咒、放置者全回收、金瓶盖引猪灵、下界合金防火）

- **「忠诚」可以附在瓶盖上**：新增 `LoyaltyEnchantMixin`，只放开"忠诚 + 瓶盖"这一种组合（引雷/激流/穿刺依旧不行），附魔台 / 铁砧 / `/enchant` 都可用，`getEnchantmentValue() = 12`。效果不是飞回来，而是把这枚瓶盖锁给放置者：带忠诚且有放置者时只有放置者能弹，别人右键连力度条都不出现，服务端也会拒绝。背包里没放过（无放置者）的瓶盖不受限制。
- **下线回收改为按放置者**：`CapSessionEvents` 现在只看 `Placer`，该玩家下线时他放置的瓶盖全部消失（不再只清在飞的，也不再受弹射者影响），避免别人弹走你的瓶盖后退服导致你收不回来。
- **金瓶盖进 `minecraft:piglin_loved`**：猪灵对它的反应与原版金锭一致（会被吸引、会捡走）；数据包 `data/minecraft/tags/items/piglin_loved.json`。
- **下界合金不怕岩浆**：下界合金瓶盖与下界合金月光宝盒在物品属性上带 `fireResistant`，掉进岩浆里也不会烧毁。
- 自检新增 `loyalty`、`netherite-fire`/`piglin-loved` 两组，全部 OK；`boxtest` 失败 0 项。
- 文档：`docs/CAPS.md` 2.3.1 更新归属/忠诚/材质特性，`docs/STATUS.md` 补 3 行与 3 条实机项。

### 2026-12-15（相对速度伤害、放置者锁、下线回收）

- **伤害改按相对速度**：`相对速度 = 瓶盖速度 − 目标速度`，迎面撞上来更疼、跟着同向跑几乎不伤；目标静止时与旧数值一致。`phystest`：铜盖 0.71（目标静止）→ 1.11（目标以 0.4 格/tick 迎面）。
- **放置者与弹射者拆成两个 UUID**：`Placer` 只有放下瓶盖的人能左键把它打成掉落物、掉落物短暂只允许他拾取；`Launcher` 负责"不打到弹射者自己"与下线回收。别人可以弹你的瓶盖，但收不走。
- **瓶盖物品不带归属数据**：把物品交易 / 丢给别人，对方重新放下就归他，转赠不受限。
- **玩家下线回收**：新增 `CapSessionEvents`，玩家断线时清除"他弹出去、还在飞"的瓶盖；落地静止的不动。
- 自检新增 `placer-lock`（他人击打被拒 / 放置者击落成功）与 `weapon-hit-closing`（相对速度）。
- 文档：`docs/CAPS.md` 2.3 改为相对速度并补边界说明、新增 2.3.1 归属表，`docs/STATUS.md` 补 3 行。

### 2026-12-15（删除放置/飞行状态位，瓶盖统一按速度判定）

- 实体不再有 `State`（PLACED / FLYING）字段，也不再把「是否剑弹射」放进同步数据：判断只有「速度是否为 0」（`isInMotion()`，阈值 0.06）。放下的、飞行的、刚落地的瓶盖是同一个东西，任何时刻都能被弹射，不需要逐处放开判断。
- `tick()` 只在有速度时跑物理；`settle()` 只做「清速度 / 清倾斜 / 清剑弹射标记」；渲染按速度切换「平躺」与「自转 + 35° 倾角」。
- 存档不再写 `State`，只写 `MotionX/Y/Z` + `WeaponThrow`；旧存档里多余的 `State` 被忽略。
- 自检数值与改前逐项一致（草 4.889 / 下沿 11.494 / 零蓄力 1.442 / 冰 8.350 / 粘液 1.035 / 空中 17.779，伤害 0.71 与 0.00），`boxtest` 失败 0 项。
- 文档：`docs/CAPS.md` 新增 2.2「统一模型」，`docs/STATUS.md` 弹射链路补一行 + 一条 P0 实机项。

### 2026-12-14（再弹射、速度伤害、等级距离、动量存档、扫掠碰撞）

- **飞行中的瓶盖可被再次弹射**：客户端拾取目标与服务端校验都不再要求 `isPlaced()`，蓄力后按新的点击位置重新定向；被别的瓶盖撞到也会强制进入飞行态。空中互相撞飞仍然只传速度、不传伤害。
- **碰撞改成扫掠检测**：一 tick 位移超过一格时会直接穿过目标，而且越过目标后中心连线朝向身后、法线判定误以为「已在远离」。现在按位移线段与候选实体包围盒求交、取最先命中的那个，把位置退回到命中点前 2cm。这就是「剑弹射打不出伤害」的真实原因。
- **伤害按速度与材质**：`伤害 = 材质基准伤害 × clamp(速度 / 普通蓄力最高速, 0.35, 1.15)`；只有剑弹射的瓶盖在飞行期间能造成伤害，空手弹射与被撞飞的都不伤；`settle()` 会清掉剑弹射标记，落地静止后不再造成伤害。`phystest`：铜盖剑弹射 0.71、同路线空手 0.00。
- **等级越高飞得越短**：满蓄力滑行距离按等级打折 `max(0.25, 1 − distance_loss_per_level × 等级)`，`distance_loss_per_level` 默认 0.03（配置 `throw` 段可调，0～0.2）。`phystest`：塑料 4.89 / 金 4.56 / 铜 3.78 格。配置版本升到 v5。
- **重启保留动量**：实体 NBT 新增 `MotionX/Y/Z`，读档时若仍是飞行态就恢复原速度，服务端重启或退出重进后瓶盖继续飞；旧存档没有这三个字段按 0 处理、下一 tick 正常落地。
- **两种弹射方式除起飞规则外完全一致**：同一套摩擦、伤害、存档、再弹射能力；副手对空投掷仍按视线定向。
- 自检：新增 `motion-roundtrip` / `relaunch` / `weapon-hit` / `barehit` 四项与三种材质的距离对比，`boxtest` 失败 0 项、`terraintest` SUCCESS。
- 文档：`docs/CAPS.md` 新增 2.2～2.5，`docs/STATUS.md` 弹射链路补 5 行与 P0/P1 实机项。

### 2026-12-14（弹射改版：点击位置定方向、方块摩擦决定动量衰减）

- **方向不再看视角**：取「瓶盖中心 − 点击点」的水平方向（台球式），点靠近自己的一侧就把它推离玩家，点右侧往左飞；蓄力条进度线性决定水平初速。
- **竖直不再看俯仰角**，只由点击高度决定：上半部分不抬升（贴地滑出）、正中给最小抬升（顶点约 0.1 格，刚好离地）、最下沿顶点约 1.5 格，区间内线性。初速 0.0768 / 0.2782 是按「重力 0.02 + 竖直阻力 0.98」逐 tick 反解的，不是 `sqrt(2gh)`。
- **方块摩擦**：新增 `physics/CapFriction`，按碰撞箱底面（`minY − 1cm`）覆盖到的方块取**最粘**的一个，每 tick 水平速度乘 `1 − base × 倍率`。空气 0.1、蓝冰 0.3、霜冰 0.4、浮冰 0.45、冰 0.5、水 0.7、砂砾/沙子 1.2、干草块 1.4、灵魂沙 1.6、蜜块 1.8、粘液块 2.0，其余 1.0。
- **标定**：`throw.full_charge_distance` 默认 5，`phystest` 实测草方块满蓄力 4.89 格；同一发在冰上 8.35 格、粘液块 1.04 格、空中段 17.78 格；点下沿顶点 1.51 格。
- **贴地滑行**：新增地面滑行分支（下落很轻时压平竖直速度、保留水平动量、不计反弹次数），修掉「滑行时每 tick 被命中点截断、位移被吃掉」的问题。
- **配置与 API**：配置升到 v4，新增 `throw.full_charge_distance` 与整段 `friction`（`default` / `air` / `blocks`，任意 `namespace:path`）；`BottleCapApi.setBlockFriction(ResourceLocation, double)` / `blockFriction(BlockState)` 支持运行时覆盖。
- **弹射包扩容**：`BottleCapThrowPayload` 增加 `dirX` / `dirZ`（归一化水平方向），客户端按点击位置算好再发；服务端校验范围后自己归一化，方向为 0 时回退到视线水平方向。
- **副手对空投掷保持旧规则**（没有点击点，只能按视线方向与俯仰角），`launch(...)` 原样保留。
- 文档：`docs/CAPS.md` 新增 2.1 一节（力学、摩擦表、标定数据、API），README 配置示例补两段，`phystest` 场景全部重写为「地面材质 × 点击高度」。

### 2026-12-14（客户端语言自检：证明中文确实生效）

- **`[langcheck]` 启动日志**：新增 `LangCheck`（客户端入口注册），启动时打印客户端当前语言代码 + 5 个抽查键的渲染结果 + jar 内 `zh_cn` / `en_us` 键数，进游戏后第 200 tick 再复检一次（首次资源重载前语言表可能未就绪）。用来一眼分辨「客户端语言是英文」和「语言表没加载」。
- **实测结论**：无头客户端（Xvfb + JDK 17 toolchain）两轮对照——`lang:en_us` 时 `copper_bottle_cap → Copper Bottle Cap`；`lang:zh_cn` 时 `→ 铜瓶盖`、`moonlight_box_copper → 铜月光宝盒`、`entity.bottlecapmod.bottle_cap → 瓶盖`、`terrain_block → 场地地形`、`command.no_box → 手上没有月光宝盒`。中英各 113 键、差集为空。
- 换句话说：物品栏显示英文只可能是客户端语言设成了英文，或装的是旧 jar；不是语言文件缺键。
- 文档：`docs/BUILD.md` 新增 3.1「语言自检」判读规则，`docs/STATUS.md` 文案链路补两行（113 键、真实客户端加载 ✅）。

### 2026-12-14（瓶盖 0.2×0.2×0.1、双语语言键补全、修飞行重力 bug）

- **尺寸再缩一半**：`BottleCapEntityRenderer` 常量改为 `HALF_LENGTH=0.1` / `HALF_WIDTH=0.1` / `HEIGHT=0.1`，实体尺寸 0.2 × 0.2 × 0.1；`ModEntities` 同步 `sized(0.2, 0.1)`，碰撞箱体积与外形一致（`getPickRadius()` 仍留 0.5）。
- **修飞行 bug（重要）**：`BottleCapEntity#tickFlight` 在未命中方块的路径上只 `setPos(to)`、**漏了 `setDeltaMovement(motion)`**，重力与阻力算完就被丢弃，速度永不衰减——表现为「空手极短蓄力点地上瓶盖侧面，水平动量极小却一路向上飞，到一定高度后消失」。补上写回后 `phystest` 五个场景 `maxRise` 由 5.3～9.3 降到 1.0～1.4，全部落地静止（`floating=false`）。
- **新增 `phystest` 自检**：`-Dbottlecap.phystest=true`，y=100 石台上跑 5 组力度/点击高度/俯仰角，打印 `maxRise` / `settleTick` / `floating`；开关已写入 `docs/BUILD.md` 3 与 `docs/COMMANDS.md` 5。
- **语言文件补全**：新增 `entity.bottlecapmod.bottle_cap`、`block.bottlecapmod.terrain_block`（`docs/TERRAIN.md` 里「语言键故意不补」的旧约定同步撤掉），中英各 113 键、键集合一致。
- **命令反馈键化**：`BoxCommand` / `CapCommand` 的 `Component.literal` 中英双语长串全部改为 `Component.translatable("bottlecapmod.command.*")`，客户端按自己的语言显示；新增 12 个 `bottlecapmod.command.*` 键（实体名、地形方块名另计）。
- 同步 `docs/CAPS.md` 3、`docs/STATUS.md`（弹射链路新增「每 tick 速度写回 ✅」、P0/P1 项尺寸与落地项）、`docs/COMMANDS.md` 5、`docs/TERRAIN.md` 4。
- **jar 入库**：本次推送带 `build/libs/bottlecapmod-1.0.0.jar`（本机 JDK 25 构建）。

### 2026-12-14（瓶盖实体改成长方体并缩到原来一半）

- 渲染：`BottleCapEntityRenderer` 从「直径 0.5、高 0.25 的八棱柱（8 边）」改成**长方体**，长 0.25 × 宽 0.25 × 高 0.125（高 = 长的一半）。顶/底面仍是物品贴图按位置映射，四个侧面仍是贴图 6～10 像素的横带，所以 23 种材质不用新画图。
- 包围盒同步：`ModEntities` 的 `sized(0.375, 0.375)` 改为 `sized(0.25, 0.125)`；`getPickRadius()` 仍留 0.5，放地上的小瓶盖照样点得中。飞行时的中心抬升仍按 `HEIGHT` 算，自动跟着变矮。
- 已知影响（需实机确认）：瓶盖变小后飞行中撞实体更难命中（`handleEntityHits` 仍是包围盒 `inflate(0.15)`，没有跟着放大），视觉比例也要真机看。文档已在 `docs/CAPS.md` 3 与 `docs/STATUS.md` 弹射链路记录。
- README「硬编码部分」措辞从「直径/高度/倾角」改为「长宽高/倾角」。

### 仓库：构建产物入库（2026-12-13）

- `.gitignore` 从「整体忽略 `build/`」改为只放行 `build/libs/*.jar`，`*-sources.jar` 与编译中间件仍不入库；首次提交 `bottlecapmod-1.0.0.jar`（226 KB）。
- 顺带确认本仓库的 `gradlew` 在 Linux 上缺执行位，已补 `+x`，clone 后可直接 `./gradlew build`。

### 2026-12-12（命令参考 docs/COMMANDS.md）

- 新增 `docs/COMMANDS.md`：把原来散在 README「命令速查」与各主题文档里的命令收成一份权威清单，逐条给出作用、参数范围（`put 1～63`、`take slot 0～62 + count 1～63`）、失败提示、返回值与等价按键；并写明「必须是玩家执行、无 `requires` 所以任何人可用、`box` 读主手回退副手、`cap info` 只读主手」这些代码里的事实。
- README 删掉「命令速查」整节（含自检命令块，已在 `docs/BUILD.md`），只留一行指向 `docs/COMMANDS.md`；文档索引加一行。
- 命令今后只在 `docs/COMMANDS.md` 维护，README 不再存命令表。

### 2026-12-10（链路状态文档 docs/STATUS.md）

- 新增 `docs/STATUS.md`：按「产物 → 传输/服务 → 消费端」拆成 8 条链路（压制、弹射、放置、月光宝盒存储、地形、政府柜台、资源与文案、构建与自检），每条一张表，状态只用 ✅ / 🟡 / 🟠 / ⛔；后半是实机清单（P0/P1/P2）与实测记录空表。
- 状态证据取自 2026-12-10 当天的自检：`boxtest` 失败 0 项、`captest` 失败 0 项、`terraintest` 的 textbook 与 moonlight_box 均 `SUCCESS`，容量对齐日志 `raw=8→9`、`16→18`、`64→63` 符合预期。
- 约定写进维护规则：状态列跟更新记录一样，每次功能改动都要改；新增链路补一行。
- 新增 `docs/CHANGELOG_ARCHIVE.md`：更新记录 20 条上限的归档位，当前未触发。
- 分支约定改为所有改动直接提交并推送 `main`，不再新建 `feat/weekN`、不开 PR。

### 文档机制：更新记录移到末尾（2026-12-10）

- 「更新记录」从正文中间移到文档最末尾（「许可」之后），新条目仍放最上面。
- 维护约定补两条：更新记录固定在文档末尾；只保留最近 20 条，多出的移到 `docs/CHANGELOG_ARCHIVE.md`（按年份分段）。当前 7 条，归档位已建（`docs/CHANGELOG_ARCHIVE.md`），暂无归档。
- 与彩虹市、钢云纪元对齐同一套文档机制：README 做索引、一主题一文档、更新日志收尾。

### week3 掉落与挖掘工具 / loader 统一（2026-12-06）

- **修复：瓶盖制作台挖了不掉东西**。`bottlecapmod:bottle_cap_press` 设了 `requiresCorrectToolForDrops()`，但仓库里没有任何 `data/minecraft/tags/blocks/mineable/pickaxe.json`——方块既不在 `mineable/pickaxe` 里又要求工具，1.20.1 判定「工具不对」，玩家用镐挖也只碎不落。
  新增 `data/minecraft/tags/blocks/mineable/pickaxe.json`（`bottle_cap_press`）与 `needs_stone_tool.json`（石镐以上），掉落表 `data/bottlecapmod/loot_tables/blocks/bottle_cap_press.json` 原本就在、内容正确，无需改动。
- 场地地形 `bottlecapmod:terrain_block` 不使用掉落表：`getDrops` 恒为空、零件在 `playerDestroy` 里单独吐出（教学书 / 练习册 / 笔袋），因此保持「不要求工具」；只登记到 `mineable/axe` 说明它是木料类方块，不影响任何判定。
- **loader 下界统一为 `>=0.16.10`**：与钢云纪元、彩虹市对齐，整合包一个 loader 版本就能同时装三个模组。`gradle.properties` 的 `loader_version` 同步 0.15.6 → 0.16.10，`fabric.mod.json` 的 `fabricloader` 下界、`docs/BUILD.md` / `docs/TESTING.md` / `docs/TRADE.md` 一并更新。
  Fabric API 保持 `0.92.2+1.20.1` 不动（它只要求 loader ≥ 0.15.6，抬 loader 不会牵连它）。README「版本兼容原则」保留原意：**loader 尽可能支持低版本，确有需求才抬到高版本**。
- 验证：`clean build` 通过（10 tasks）；`boxtest` / `captest` / `terraintest` 三项自检按文档命令全部通过。

### week3 构建与兼容（2026-12-06）

- **loader 下界从 `>=0.20.1` 降到 `>=0.15.6`**：整合包里其它 Fabric 模组普遍还在 0.15.x，原先只要装本模组就逼着整个整合包升加载器，不装则模组静默不加载。新下界由 Fabric API 决定（`0.92.2` 要求 loader ≥ 0.15.6），已按该组合实测编译 + 自检。
  同时 `fabric_api_version` 从 `0.92.12+1.20.1` 退到 `0.92.2+1.20.1`（0.92.6 起就要求 loader ≥ 0.16.10，与低版本目标冲突）；README 新增「版本兼容原则」：**loader 尽可能支持低版本，确有需求才抬到高版本**。
- **`loom_version` 从 `1.19-SNAPSHOT` 钉成 `1.19.7`**：SNAPSHOT 会随上游随时换实现（当天解析到的其实就是 1.19.7），某天上游一改就可能编译失败或产物行为漂移；钉死后构建可复现。
- 文档同步：`docs/BUILD.md` 环境表、`docs/TESTING.md` 实机前置、`docs/TRADE.md` 验收前置里的 loader / Fabric API 版本改为现行值（此前 BUILD.md 写的是 `0.92.6`，与 `gradle.properties` 的 `0.92.12` 已经不一致）。
- **修复：`-Dbottlecap.terraintest=true` 形同虚设**。`TerrainSelfTest` 的开关读的是 `bottlecap.selftest`，而 README / `docs/BUILD.md` / `docs/TERRAIN.md` / `docs/TESTING.md` 四份文档写的都是 `bottlecap.terraintest`，照文档跑等于什么都没测（日志里一个字都不出）。改为以 `terraintest` 为准、旧名 `selftest` 仍兼容，日志前缀统一 `[terraintest]`。
  实测：`textbook` / `moonlight_box` 均 `result=SUCCESS dropped=0`，容量阶梯 `0→9 / 8→9 / 16→18 / 63→63（不可扩）/ 64→63` 全部符合预期。
- **`runServer` / `runClient` 改用 Java 17 启动**：低版本 loader 自带的 Mixin 0.8.5 读不了 JDK 25 的类文件版本，在 JDK 25 上启动直接 `ClassNotFoundException: java.lang.System`；`build.gradle` 给所有 `JavaExec` 任务挂了 Java 17 toolchain（构建本身仍需 JDK 25）。

### week2 文档拆分（2026-12-06）

- **根因**：README 涨到 244 行，玩法、数值、兼容、配置、命令混在一处，改一个价格要翻半个文件，交叉引用也没法指名章节。按钢云纪元的做法改成「README 门面 + `docs/` 一主题一文件 + 数字章节 + 文档索引」。
- 新增 `docs/CAPS.md`（23 级材质全数值、放置/弹射分界、制作台、来源 NBT）、`docs/BOX.md`（容量/界面/NBT/扩容）、`docs/TERRAIN.md`（零件/放置规则/锚点/渲染）、`docs/TRADE.md`（白名单+物价表双门、9 档定价、验收命令）、`docs/BUILD.md`（JDK25/17、自检开关、锁文件坑）、`docs/TESTING.md`（实机清单，每项带服务端等效命令）。
- README 收敛为：内容一览（一行一主题 + 指针）、文档索引、命令速查、配置示例、模组接口、构建、分支约定、更新记录。
- 文档索引里新增「什么时候看」一列，新增文档必须登记，否则等于没写。

### week2 文档机制

- 新增 `docs/VERSIONING.md`：开发中版本号 = 下一个正式版号；`1.0.0` 发布后下一个测试版改 `1.1.0`（等通知）；版本不跟 `feat/weekN` 分支走，只在 `main` 发版时递增；测试版之间不保证存档兼容，正式版起向前兼容。
- README 增加「文档索引」与维护约定：一个主题一个文档、文档随代码同提交、每次改动进更新记录。

### week2（测试版）

- **语言本地化收口**：材质名、地形名全部走 `bottlecapmod.material.<key>` / `bottlecapmod.terrain.<id>`，中英各 99 键对齐；调试命令反馈统一中英双语。
- **月光宝盒容量**：9 起、每次扩容 +9、63 封顶；下界合金宝盒改由锻造台升级；配置 v2 自动迁移。
- **统一命令根**：`/bcbox` 等旧命令并入 `/bottlecap box ...`，新增 `/bottlecap cap info` 查看材质、标签、NBT 来源与显示名。
- **瓶盖来源按枚记录**：压制台在一批开始时记下原料所属命名空间，写进产出物的 `SourceMod` NBT，显示名据此拼后缀（如 `Tin Bottle Cap (thermal)`）；老物品无 NBT 时回退到标签推导，不补写。
- **E 键开盒**：手持月光宝盒按 E 打开界面，走独立的开盒请求包，服务端自行读取手持物品。
- **全部贴图重绘**：59 张 16×16 贴图改为原版风格像素画，生成器固定在 `tools/gen_textures.py`，固定随机种子可复现。
- **自检自动关服**：`-Dbottlecap.*test=true` 跑完自检后服务端自行退出，避免残留进程占 Gradle 缓存锁。
- **模板清理**：删除 Fabric 模板自带的两个空注入 mixin（`ExampleMixin` / `ExampleClientMixin`），`fabric.mod.json` 的占位简介/作者/链接改为真实信息，`build.gradle` 去掉未使用的 `maven-publish` 与空 `repositories`，根目录占位脚本 `gen_assets.py` 删除。
- **模组图标重绘**：`assets/bottlecapmod/icon.png` 改为 128×128 铜色瓶盖，与贴图同一套像素画法，生成器在 `tools/gen_icon.py`。
- **许可改为 MIT**：由模板默认的 CC0-1.0 换成 MIT，jar 内随包分发 `LICENSE_bottlecapmod`。
- **修复：不拿宝盒时 E 打不开物品栏**。根因是客户端 tick 里无条件先 `keyInventory.consumeClick()` 再判断手上有没有盒子，E 被吞掉后原版拿不到这次点击，物品栏永远打不开；改为先判断手持物，只有拿着月光宝盒才吃掉这次按键（`f53eea4`）。
  服务端等效验证：空手执行 `/bottlecap box open` 应提示"手上没有月光宝盒"，手持宝盒执行才开界面。
- **政府柜台定价**：钢云纪元改版后政府柜台只认物价表（`data/steelcloud/prices.json`），白名单内的瓶盖缺价仍会被丢在补货阶段。现改为对接 `PriceTableExtension#addItemPrice`，按原料成本给等级 ≤ 8 的 9 种瓶盖逐种补价
  （塑料 4 / 软木塞 1 / 金 20 / 铝 1 / 锡 5 / 锌 5 / 铜 9 / 银 11 / 树脂 1，收购价由对方按 90% 算），且收购价一律不高于原料成本，避免"压盖卖政府"套利；价格可在 `government_trade.prices` 覆盖。
  服务端实测（真实服务端 + RCON）：日志 `并补价 9 种瓶盖`，`/steelcloud society price "bottlecapmod:copper_bottle_cap"` 回"卖价 9 / 收购价 8"，`steel_bottle_cap` / `diamond` / `netherite` / `lead` 均"不卖 / 不收"；
  首启模板含 `config_version:3` 且日志 `priced caps = 9`；把配置改回 v2 无 `prices` 段后重启，日志报"配置已升级到 v3"并自动补回价格。

存档兼容口径：测试版之间不保证兼容；发布正式版之后，所有新版本须兼容全部旧正式版。
