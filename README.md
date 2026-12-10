# Bottle Cap Mod（瓶盖模组）

Minecraft **1.20.1** / Fabric。瓶盖是一种可弹射、可合成、可收藏的小玩意儿，也是本模组的"货币级"通用材料；
月光宝盒用来装瓶盖，场地地形用来摆课本、练习册和笔袋。

本文件只做门面：一览、命令、配置入口和更新记录。细节按主题拆在 `docs/` 下。

> 本文件为双语：上半为中文，English version below；更新记录只保留中文，放在文件最末尾。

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
| `README.md` | 内容一览、命令速查、配置示例、更新记录 | 第一次进仓库 |
| `docs/CAPS.md` | 材质表（23 级全数值）、放置/弹射分界、制作台、来源 NBT | 改数值、加材质、查配方 |
| `docs/BOX.md` | 月光宝盒容量、界面、NBT、扩容配方 | 改盒子手感或存储 |
| `docs/TERRAIN.md` | 场地地形零件、放置规则、锚点、渲染 | 改地形摆放或渲染 |
| `docs/TRADE.md` | 与钢云纪元的白名单/物价表对接、定价表、验收命令 | 动兼容代码、调价 |
| `docs/BUILD.md` | 构建环境、自检开关、常见坑 | 构建失败、配环境 |
| `docs/TESTING.md` | 必须真人客户端验证的清单（带服务端等效命令） | 并 main 前、发版前 |
| `docs/STATUS.md` | 链路状态（产物→服务→消费端）+ 实机清单 P0/P1/P2 + 实测记录 | 开发中途对进度、并 main 前挑要测的项 |
| `docs/VERSIONING.md` | 版本号规则、递增时机、发版清单 | 改版本号、发版 |
| `docs/CHANGELOG_ARCHIVE.md` | 更新记录超出 20 条后的归档 | 查已归档的历史条目 |

**维护约定**：一个主题一个文档，不再新开"临时说明.md"；文档与代码同一次提交；**每次代码或功能改动必须在「更新记录」写一条**，并同步受影响文档的对应章节（配置键、兼容口径、接口说明）。`docs/STATUS.md` 的状态列与更新记录同等地位，改动后必须一起动。

- **更新记录固定在文档末尾**（当前在「许可」之后），不再插在正文中间；新条目加在最上面，按周次/日期倒序。
- 更新记录只保留**最近 20 条**，多出的整段移到 `docs/CHANGELOG_ARCHIVE.md`（按年份分段）；当前 7 条，归档位已建（`docs/CHANGELOG_ARCHIVE.md`），暂无归档。

## 命令速查

根命令 `/bottlecap`，两个分区。所有命令都先校验手持物，空手会明确报错。

| 命令 | 等价操作 |
| --- | --- |
| `/bottlecap box open` | 手持月光宝盒按 E |
| `/bottlecap box dump` | 看盒子界面里有什么 |
| `/bottlecap box put <n>` | 背包里 shift 点击瓶盖 |
| `/bottlecap box take <slot> [n]` | 从槽位拖出瓶盖 |
| `/bottlecap box moveall` | shift 把盒子倒空 |
| `/bottlecap cap info` | 看手持瓶盖的材质 key、等级、耐久、标签、`SourceMod` 与显示名 |

服务端自检（无客户端，跑完自动关服）：

```bash
JAVA_TOOL_OPTIONS="-Dbottlecap.boxtest=true"     ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.captest=true"     ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.terraintest=true" ./gradlew runServer
```

各项检查内容见对应文档末节。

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
  }
}
```

- `government_trade.*`：白名单等级上限与政府卖价（0 = 不交易），详见 `docs/TRADE.md`；
- `moonlight_box.*`：盒子容量与可存等级跨度，详见 `docs/BOX.md`；
- `bottle_cap_press.*`：每枚 tick 数、模具档数、掉档概率、无容器时的摆放步长，详见 `docs/CAPS.md` 4；
- 配置版本号 `config_version` 随结构变化递增，旧配置启动时自动补齐缺失段。

**有意保留为硬编码的部分**：`CapMaterial` 的耐久/伤害/反弹保留率/反弹次数（战斗平衡）、`massGrams`/`capsPerUnit`（配方换算）、
`TerrainType` 的零件尺寸（几何）、`BottleCapEntityRenderer` 的直径/高度/倾角（美术）。这几类不开放配置，避免整合包改坏碰撞与手感。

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

## 开发分支约定

- 所有改动**直接提交并推送到 `main`**，不新建 `feat/weekN` 分支、不开 PR；
- 历史周分支（`feat/week1`、`feat/week2`）只作存档保留，不再追加提交。

## 许可

MIT，见 `LICENSE`。可以自由使用、修改、分发，包括商用，保留版权与许可声明即可。

---

# Bottle Cap Mod (English)

Minecraft **1.20.1** / Fabric. A bottle cap is a small thing you can flick, craft and collect, and the mod's "currency-grade" common material;
the Moonlight Box stores caps, and terrain blocks hold textbooks, workbooks and pencil cases.

This file is a shop window only: overview, commands, config entry points and changelog. Details are split by topic under `docs/`.

> Chinese version above, English version here. The changelog is kept in Chinese only, at the end of this file.

## Contents at a glance

| Topic | One line | Details |
| --- | --- | --- |
| Bottle caps | 23 tiers, plastic 0 → netherite 22, each with its own durability / damage / bounce / mass | `docs/CAPS.md` |
| Press | Insert a mould plus one unit of material to press out 2–8 caps; no GUI, right click and hoppers only | `docs/CAPS.md` 4 |
| Flicking | Aiming at air charges a flick; hitting a block costs durability | `docs/CAPS.md` 2 |
| Placing | Aiming at a block right-clicks a cap onto that floor cell | `docs/CAPS.md` 2 |
| Moonlight Box | 23 tiers, starts at 9 slots, +9 per upgrade, cap 63, stores caps up to "own tier + 2" | `docs/BOX.md` |
| Terrain blocks | Several parts (textbook / workbook / pencil case / moonlight box) stacked in one block, collision follows the click position | `docs/TERRAIN.md` |
| Steelcloud compatibility | Registers a whitelist source with the government counter and prices every cap type; tiers ≤ 8 are tradable | `docs/TRADE.md` |

## Documentation index

| Doc | Purpose | When to read |
| --- | --- | --- |
| `README.md` | Overview, command reference, config sample, changelog | First time in the repo |
| `docs/CAPS.md` | Material table (all values for the 23 tiers), place/flick boundary, press, source NBT | Changing values, adding materials, checking recipes |
| `docs/BOX.md` | Moonlight Box capacity, UI, NBT, upgrade recipe | Changing box feel or storage |
| `docs/TERRAIN.md` | Terrain parts, placement rules, anchors, rendering | Changing terrain placement or rendering |
| `docs/TRADE.md` | Steelcloud Era whitelist/price-table integration, price table, acceptance commands | Touching compatibility code, adjusting prices |
| `docs/BUILD.md` | Build environment, self-test switches, common pitfalls | Build failures, environment setup |
| `docs/TESTING.md` | Checklist that needs a real client (with server-side equivalents) | Before merging to main, before a release |
| `docs/STATUS.md` | Link status (product → service → consumer) + P0/P1/P2 live checklist + results table | Checking progress mid-development, picking what to test before merging |
| `docs/VERSIONING.md` | Version rules, when to increment, release checklist | Bumping versions, releasing |
| `docs/CHANGELOG_ARCHIVE.md` | Archive for changelog entries beyond 20 | Looking up archived history |

**Maintenance rules**: one topic per doc, no ad-hoc "notes.md"; docs change in the same commit as the code; **every code or feature change needs a changelog entry** plus updates to the affected doc sections (config keys, compatibility rules, API notes). The status column in `docs/STATUS.md` carries the same weight as the changelog and must move with it.

- **The changelog is fixed at the end of the document** (currently after "Licence"), never in the middle; newest entry first, ordered by week/date descending.
- Keep only the **latest 20 entries**; older ones move to `docs/CHANGELOG_ARCHIVE.md` (split by year). Seven entries today, the archive slot exists, nothing archived yet.

## Command reference

Root command `/bottlecap`, two branches. Every command validates the held item first and errors clearly on an empty hand.

| Command | Equivalent action |
| --- | --- |
| `/bottlecap box open` | Press E while holding a Moonlight Box |
| `/bottlecap box dump` | Show what is inside the box UI |
| `/bottlecap box put <n>` | Shift-click caps in the inventory |
| `/bottlecap box take <slot> [n]` | Drag caps out of a slot |
| `/bottlecap box moveall` | Shift-click to empty the box |
| `/bottlecap cap info` | Show the held cap's material key, tier, durability, tags, `SourceMod` and display name |

Server-side self-tests (no client, the server shuts itself down when done):

```bash
JAVA_TOOL_OPTIONS="-Dbottlecap.boxtest=true"     ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.captest=true"     ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.terraintest=true" ./gradlew runServer
```

Each check is described in the last section of its doc.

## Configuration

The template is generated at `config/bottlecapmod.json` on first start; restart to apply, out-of-range values are clamped.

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
  }
}
```

- `government_trade.*`: whitelist tier ceiling and government sell prices (0 = no trade), see `docs/TRADE.md`;
- `moonlight_box.*`: box capacity and the tier headroom it can store, see `docs/BOX.md`;
- `bottle_cap_press.*`: ticks per cap, mould tiers, mould downgrade chance, placement step without a container, see `docs/CAPS.md` 4;
- `config_version` increments with structural changes; old configs get missing sections added on startup.

**Deliberately hard-coded**: `CapMaterial` durability / damage / bounce retention / bounce count (combat balance), `massGrams` / `capsPerUnit` (recipe conversion),
part sizes in `TerrainType` (geometry), and diameter / height / tilt in `BottleCapEntityRenderer` (art). These stay out of config so a modpack cannot break collision or feel.

## Mod API

`com.oolongmen.bottlecapmod.api.BottleCapApi`:

```java
boolean isBottleCap(ItemStack stack);     // is this one of our caps
int levelOf(ItemStack stack);             // tier (0-based), -1 for non-caps
int maxGovernmentTradeLevel();            // configured government trade ceiling
boolean isGovernmentTradeable(ItemStack); // is a cap && tier <= ceiling
```

Other mods should call `BottleCapApi.isGovernmentTradeable(stack)` so compatibility checks share one rule set.

## Version compatibility policy

**Fabric Loader should support as low a version as possible**: the lower bound defaults to the lowest loader that runs on 1.20.1, so old modpacks need not upgrade the whole loader for this mod; **a higher version is allowed when there is a real need** (e.g. a change requires a newer loader or Fabric API), and only then are `loader_version` and the `fabric.mod.json` `depends` raised together, with a changelog line naming the requirement.

The current lower bound is **`fabricloader >= 0.16.10`**: aligned with Steelcloud Era and CaihongCity, so one loader version installs all three mods.
Fabric API stays at `0.92.2+1.20.1` (it only needs loader ≥ 0.15.6; the mod no longer relies on it to keep the bound low); pushing the loader down to 0.15.x again would only split the install requirements of the three repos.

## Build

```bash
./gradlew build        # output build/libs/bottlecapmod-1.0.0.jar
./gradlew runServer
```

Gradle / Loom need **JDK 25** to run; the output is **Java 17** bytecode; the mod declares `fabricloader >= 0.16.10`.
Offline builds, lock files and `runClient` asset downloads are covered in `docs/BUILD.md`.

## Branch policy

- Every change is **committed and pushed straight to `main`**; no `feat/weekN` branches, no PRs;
- historical week branches (`feat/week1`, `feat/week2`) are kept as archives and get no further commits.

## Licence

MIT, see `LICENSE`. Free to use, modify and redistribute, including commercially, as long as the copyright and licence notice are kept.

---

## 更新记录（仅中文）

### 2026-12-11 README 双语

- README 改为中英双语：中文全文在前，英文全文在后；更新记录只保留中文，放在文件最末尾。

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
