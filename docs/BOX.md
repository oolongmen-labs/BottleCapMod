# 月光宝盒

23 个等级，与瓶盖等级共用同一把尺子（`MoonlightBoxTier` 枚举序号 = 等级 = 能装的瓶盖档次）。

## 1. 容量

| 参数 | 默认 | 配置键 |
| --- | --- | --- |
| 初始容量 | 9 | `moonlight_box.default_capacity` |
| 每次扩容步长 | +9 | `moonlight_box.capacity_step` |
| 容量上限 | 63 | `moonlight_box.max_capacity` |
| 可存等级跨度 | +2 | `moonlight_box.store_head_room` |

- 行数 = 容量 ÷ 9，所以 9/18/…/63 对应 1～7 行，界面是一行 9 格的箱子式容器，上区存瓶盖、下区是玩家背包；
- 上区只收瓶盖，**一格一枚**，不受堆叠数影响；
- 存限制：**等级 i 的盒子只能装等级 ≤ i + 2 的瓶盖**，低等级永远能装。塑料盒（0）能装到金（2），铁盒（14）能装到黑曜石（16）。
- 战利品表里的盒子容量也跟着 `default_capacity` / `capacity_step` 走。

## 2. 打开方式

| 方式 | 说明 |
| --- | --- |
| 手持盒子按 **E** | 打开盒子界面，**替代**原版物品栏（不会同时弹出物品栏） |
| `/bottlecap box open` | 与 E 键等价的命令，走同一份代码 |

E 键走独立请求包 `OpenMoonlightBoxPayload`，服务端自行读取手持物品，客户端不传槽位。

> 已知历史坑：客户端 tick 曾经无条件先 `consumeClick()` 再判断手上有没有盒子，导致空手按 E 被吞、物品栏永远打不开。现在顺序固定为「先判断手持 → 拿着盒子才吃这次按键」。

## 3. 物品栏内的快捷交互

保留收纳袋同款操作，不必开界面：

| 操作 | 结果 |
| --- | --- |
| 光标拿着盒子，右键背包空格 | 从盒子掏一枚放进该格 |
| 光标拿着盒子，右键一格瓶盖 | 把那一枚吸进盒子（放不进去就原样退回该格） |
| 光标空着，右键背包里的盒子 | 掏一枚到光标 |
| 光标拿着瓶盖，右键背包里的盒子 | 存一枚进去 |

只响应**单只盒子 + 右键**；带音效（取出 = `BUNDLE_REMOVE_ONE`，存入 = `BUNDLE_INSERT`）。

## 4. 合成与扩容

- **合成**（无序）：4 木板 + 2 枚同级瓶盖 + 1 玻璃板 → 对应等级的盒子。23 个等级各一条，`data/bottlecapmod/recipes/moonlight_box_<key>.json`。
- **扩容**：3×3 里放一个盒子 + 一枚同等级原料，自定义配方类型 `bottlecapmod:moonlight_box_upgrade`，**搬运整个 NBT**（容量与内容物都不丢）。
  - 例：铜盒 + 铜锭 → 容量 +9 的铜盒；`data/bottlecapmod/recipes/moonlight_box_upgrade_<key>.json`。
- **下界合金盒**：走锻造台，由钻石盒升级，不参与有序合成。

## 5. 数据（NBT）

存在物品自身的 tag 上，`MoonlightBoxStorage` 只做"容器视图"，改动立刻写回同一个 `ItemStack`：

| 键 | 类型 | 说明 |
| --- | --- | --- |
| `Capacity` | int | 容量，读时先按 `capacity_step` 向上对齐、再夹到 `[default, max]` |
| `Items` | list\<compound\> | 每个 compound 是标准物品序列化，`Slot` 由列表下标隐含 |

容量读取有三步（`MoonlightBoxItem#capacity`）：空/缺省取默认值 → 大于默认值时按步长**向上对齐**（旧存档的 8/16/24 会显示成 9/18/27，不会出现"半档"）→ 夹到 `[default, max]`。这是为了兼容旧存档，不写回。

瓶子一放成地形，容量与内容物跟着**方块实体**走（见 `TERRAIN.md`），拆掉时原样掉回。

## 6. 命令与验收

| 命令 | 等价操作 |
| --- | --- |
| `/bottlecap box open` | 手持盒子按 E |
| `/bottlecap box dump` | 看界面里有什么（逐格打印） |
| `/bottlecap box put <n>` | 背包里 shift 点击瓶盖 |
| `/bottlecap box take <slot> [n]` | 从槽位把瓶盖拖出来 |
| `/bottlecap box moveall` | 界面里 shift 把盒子倒空 |

所有命令都先校验手持物，空手会返回"手上没有月光宝盒 / No moonlight box in hand"。

服务端自检（无客户端，假玩家 `bcboxtest`）：

```bash
JAVA_TOOL_OPTIONS="-Dbottlecap.boxtest=true" ./gradlew runServer
```

逐项检查：容量 9 / 行数 1 / 存 5 枚 / 重开仍是 5 枚 / 第 0 格是塑料瓶盖 / 装满 9 格 / 第 10 枚被拒 /
铁瓶盖被拒 / 取第 2 格后剩 8 枚且第 0 格不受影响 / 扩容后 3 行且内容不丢 / shift 存入 3 枚 / shift 倒空后回到背包 / 命令树存在。
日志形如 `[boxtest] PASS 容量 (capacity=9)`，最后一行是失败计数，跑完自动关服。
