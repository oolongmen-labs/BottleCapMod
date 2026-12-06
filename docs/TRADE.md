# 兼容：钢云纪元

安装《钢云纪元：核心》+《钢云纪元：社会》时，本模组把瓶盖接进对方的政府柜台。对接走**反射**，不编译依赖，
未安装或接口变动时静默降级，不影响单独使用。

## 1. 两道门：白名单 + 物价表

政府柜台要卖出一样东西，必须同时过两关：

| 关卡 | 本模组的动作 |
| --- | --- |
| 售卖白名单 | `SalePolicyService#registerSource(id, priority, predicate)` 注册一个来源 |
| 物价表 | `PriceTableExtension#addItemPrice(Identifier, long)` 逐种补"政府卖价" |

- 白名单：`Identifier("bottlecapmod", "bottlecap-trade-whitelist")`，判定 = **是瓶盖，且等级 ≤ `government_trade.max_cap_level`（默认 8）**；
- 对方的白名单是三处并集（内置数据 / 配置 / 模组 API），货币、钱包、附魔物品仍被对方硬性拒绝；
- **只进白名单不够**：改版后的柜台只认 `data/steelcloud/prices.json` 里的价，表里没价的物品在补货阶段直接被丢掉。瓶盖是模组物品，表里本来没有，所以必须补价；
- 补价通过 `PriceTableExtension`，该方法注册的价**不随数据文件重载清空**，且优先于数据文件；
- **等级 > 8 的瓶盖连价都不补**：即使以后有人调高白名单上限，也不会被柜台自动上架。

## 2. 定价

补的是"政府卖价"，**收购价由钢云按买价 × 90% 向下取整**自动算（`sell = -1` 是该方的"只卖不收"哨兵）。

定价按**原料在政府物价表里的成本**反推：

| 等级 | 瓶盖 | 原料成本推算 | 政府卖价 | 收购价 |
| --- | --- | --- | --- | --- |
| 0 | 塑料 | (3 黏液球 30 + 1 煤 24) / 2 塑料 / 8 枚 ≈ 3.4 | 4 | 3 |
| 1 | 软木塞 | 木板 2 CHB / 6 枚 ≈ 0.33 | 1 | 不收 |
| 2 | 金 | 金锭按同质量折价 ≈ 19.4 / 枚 | 20 | 18 |
| 3 | 铝 | 5.81 g / 7 枚 ≈ 0.78 | 1 | 不收 |
| 4 | 锡 | 15.70 g / 3 枚 ≈ 4.9 | 5 | 4 |
| 5 | 锌 | 15.33 g / 3 枚 ≈ 4.8 | 5 | 4 |
| 6 | 铜 | 铜锭 18 CHB / 2 枚 = 9 | 9 | 8 |
| 7 | 银 | 22.56 g / 2 枚 ≈ 10.5 | 11 | 9 |
| 8 | 树脂 | 2.47 g / 6 枚 ≈ 0.41 | 1 | 不收 |

两条约束：

- **收购价 ≤ 原料成本**：拿锭压盖卖给政府不会凭空生钱；
- **卖价 ≥ 成本**：政府不会比玩家自己压更便宜地倾销（软木塞、铝、树脂这类成本不到 1 CHB 的按最低 1 收）。

等级 9 以上一律 0，即不进白名单、不补价、柜台上下都不出现。价格可在 `government_trade.prices` 覆盖。

## 3. 为什么走反射

两边映射不同（钢云用 Yarn，本模组用 mojmap），所以对接代码只依赖对方**非 Minecraft** 的类名与方法名：

```java
// SteelCloudTradeCompat
SalePolicyService#registerSource(Identifier, int, Predicate<ItemStack>)
PriceTableExtension#addItemPrice(Identifier, long)
```

- 方法按「名字 + 参数类型」查找，找不到就跳过该步骤，不抛异常；
- 未装钢云时整段不执行，日志不会刷错误；
- 对接成功时日志形如：`已向钢云纪元：社会注册政府售卖白名单来源（瓶盖等级 ≤ 8），并补价 9 种瓶盖`。

## 4. 命令与验收

前置：真实服务端装好钢云 core + society + industry，本模组 jar 同样要求 `fabricloader >= 0.16.10`。

| 检查 | 命令 / 动作 | 期望 |
| --- | --- | --- |
| 来源已注册 | 看启动日志 | `已向钢云纪元：社会注册政府售卖白名单来源（瓶盖等级 ≤ 8），并补价 9 种瓶盖` |
| 白名单生效 | `/steelcloud society reload` 后看日志 | `白名单已加载：物品 83 / 标签 11 / 外部来源 1` |
| 单价 | `/steelcloud society price "bottlecapmod:copper_bottle_cap"` | `政府卖价 9 / 收购价 8（表 v…）` |
| 高等级 | `/steelcloud society price "bottlecapmod:steel_bottle_cap"` | `不卖 / 不收` |
| 售货员 | `/steelcloud society clerk list` | 有政府售货员（没有就 `/steelcloud society clerk spawn treasury`） |
| 上架 | 先 `/give` 自带一个铜瓶盖（对方有"曾持有过才解锁"的门槛），再 `/steelcloud society clerk restock <id>` | 日志出现 `上架 bottlecapmod:copper_bottle_cap` |
| 成交 | GUI 买卖，或 `/steelcloud society trade ...` | 扣款交货、收购价 = 卖价 90% |

`price` 子命令用 `StringArgumentType.string()`，**物品 id 必须带引号**，否则报 `Expected whitespace to end one argument`。

## 5. 版本窗口

- 对接基于钢云 `PriceTableExtension`（`steelcloud-era` 引入于物价表 v1.2 之后的 `c4d0808`）；
- 钢云 MAJOR 变更时必须重跑第 4 节的验收；
- 对方接口消失时本模组照常工作，只是瓶盖不再出现在柜台（白名单来源仍在，价格为空）。

## 6. 已知边界

- 政府柜台补货有三道门：白名单 → 已解锁（`knowledge.isKnown`）→ 有价（`priceOf`）。**没有"玩家卖给政府"以外的链路**，所以测试前必须先让玩家拿到过该瓶盖；
- `clerkPurchaseKinds` 每轮只随机 8 卖 8 收，瓶盖不保证每轮都出现在收购区；
- 树脂瓶盖的原料 `minecraft:resin_brick` 需要 `vanillabackport`，未装该模组时等级 8 不存在，价表里那一条自然用不上。
