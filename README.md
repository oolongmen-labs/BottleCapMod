# Bottle Cap Mod（瓶盖模组）

Minecraft **1.20.1** / Fabric。瓶盖是一种可弹射、可合成、可收藏的小玩意儿，也是本模组的"货币级"通用材料；
月光宝盒用来装瓶盖，场地地形用来摆课本、练习册和笔袋。

## 内容一览

| 类别 | 内容 |
|---|---|
| 瓶盖 | 23 个等级：塑料、软木塞、金、铝、锡、锌、铜、银、树脂、青金石、铅、黄铜、紫水晶、青铜、铁、镍、黑曜石、绿宝石、辉夜石、铀、钢、钻石、下界合金 |
| 合成 | 一个瓶盖模具 + 一枚原材料锭/宝石 → 一枚瓶盖，返还模具；下界合金瓶盖在锻造台用下界合金升级模版 + 钻石瓶盖；塑料瓶盖由 3 黏液球 + 1 煤炭 → 2 塑料再合成 |
| 弹射 | 手持瓶盖右键蓄力（经验条变成力度条，像马跳跃那样往复），松手弹出；空手/剑右键可改变弹射方式，撞击后才扣耐久 |
| 月光宝盒 | 23 个等级，初始容量 8、每次扩容 +8、上限 64；只能存比自身高两级的瓶盖；可放置成地形 |
| 场地地形 | `terrain_block` 一格内叠加多个零件（课本/练习册/笔袋/月光宝盒），碰撞箱按点击位置精确定位 |

### 月光宝盒
- 物品栏内与收纳袋同款交互：右键空格取一枚、右键瓶盖格吸一枚，**只在 GUI 内生效**；
- 右键方块 = 放置成场地地形，盒子里的瓶盖与容量**跟着方块走**，拆掉时原样掉回；
- 扩容配方：3×3 里放一个盒子 + 一枚同等级原材料锭（自定义配方类型 `bottlecapmod:moonlight_box_upgrade`，搬运 NBT）。

### 场地地形
- 一格内的所有零件存在方块实体的 `Parts` 列表里，每个零件记录格内局部坐标、尺寸、朝向；
- 合并放置超过 1 格或撞到实体 → 提示"放置失败：没有足够的空间，请按下潜行键重新放置"；
- 放着月光宝盒的地形会带一条 `box-exists` 特殊点，指向盒子顶端中心（格内局部坐标），供后续玩法取用。

## 兼容：钢云纪元

安装《钢云纪元：核心》+《钢云纪元：社会》时，本模组会向对方的售卖白名单注册一个来源：

```
SalePolicyService#registerSource(Identifier("bottlecapmod", "bottlecap-trade-whitelist"), 50, predicate)
```

判定规则：**是瓶盖，且等级 ≤ `government_trade.max_cap_level`（默认 8，即塑料 0 ～ 树脂 8）**。
对方的白名单是三处并集（内置数据 / 配置 / 模组 API），因此政府售货员会把这一档瓶盖当作可交易物资，
货币、钱包、附魔物品仍然被对方硬性拒绝。

两边映射不同（隔壁 Yarn、本模组 mojmap），所以对接代码走**反射**，只依赖对方非 Minecraft 的类名与方法名，
未安装时安静跳过、不影响单独使用。实现见 `com/oolongmen/bottlecapmod/compat/SteelCloudTradeCompat.java`。

## 配置

首次启动会在 `config/bottlecapmod.json` 生成模板，改完重启生效，数值越界会自动夹到合法范围。

```json
{
  "government_trade": { "max_cap_level": 8 },
  "moonlight_box": {
    "default_capacity": 8,
    "capacity_step": 8,
    "max_capacity": 64,
    "store_head_room": 2
  }
}
```

- `government_trade.max_cap_level`：允许进入政府白名单的最高瓶盖等级（0 基，塑料 = 0）；
- `moonlight_box.*`：盒子初始容量、每次扩容步长、容量上限、盒子相对瓶盖的可存等级跨度；
- 战利品表里的盒子容量（初始 / 初始 + 步长）也跟着这两个数值走。

**有意保留为硬编码的部分**：`CapMaterial` 里的耐久、伤害、反弹保留率、反弹次数属于战斗平衡表；
`TerrainType` 里的书本尺寸属于几何设定。这两类没有开放配置接口，避免整合包随手改坏碰撞与手感。

## 模组接口

`com.oolongmen.bottlecapmod.api.BottleCapApi`：

```java
boolean isBottleCap(ItemStack stack);     // 是否本模组的瓶盖
int levelOf(ItemStack stack);             // 等级（0 基），非瓶盖返回 -1
int maxGovernmentTradeLevel();            // 当前配置的政府交易上限
boolean isGovernmentTradeable(ItemStack); // 是瓶盖 && 等级 ≤ 上限
```

其它模组想做自己的兼容判定，直接调 `BottleCapApi.isGovernmentTradeable(stack)` 即可复用同一套口径。

## 构建

```bash
./gradlew build        # 产物在 build/libs/bottlecapmod-1.0.0.jar
./gradlew runServer    # 起一个开发服务器
```

## 许可

CC0-1.0。
