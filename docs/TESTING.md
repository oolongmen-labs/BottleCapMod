# 实机测试清单

只列**必须真人客户端验证**的项；每条给出服务端等效命令，能用命令顶的先跑命令。

## P0 并 main 前

### 1. 装盒：E 键与界面

- [ ] 空手按 E 打开原版物品栏
- [ ] 手持月光宝盒按 E 打开盒子界面，且**不**打开物品栏
- [ ] 右键空槽取一枚、右键瓶盖格吸一枚、shift 全部倒空
- [ ] 放入高于"盒子等级 + 2"的瓶盖被拒

服务端等效：

```
/bottlecap box open
/bottlecap box put 5
/bottlecap box take 0 1
/bottlecap box moveall
/bottlecap box dump
```

批量回归：`JAVA_TOOL_OPTIONS="-Dbottlecap.boxtest=true" ./gradlew runServer`

### 2. 放置与弹射的分界

- [ ] 准星指着方块右键 = 放到该格地面
- [ ] 准星指着空气长按蓄力、松手弹射
- [ ] 刚放下的瓶盖不会被同一次按住弹飞

服务端等效：放置部分跑 `-Dbottlecap.terraintest=true`；弹射没有等效命令，只能实机。

### 3. 弹射手感

- [ ] 力度条往复速度
- [ ] 反弹次数与反弹后保留的速度
- [ ] 撞击扣耐久、35° 自转倾角
- [ ] 改变弹射方式（空手/剑右键）是否易发现

无服务端替代品。

## P1 真实整合包

### 4. 政府柜台买卖瓶盖

- [ ] 先 `/give` 一个铜瓶盖（对方有"曾持有过才解锁"的门槛）
- [ ] `/steelcloud society clerk list` 拿到售货员 id，`/steelcloud society clerk restock <id>`，日志出现 `上架 bottlecapmod:copper_bottle_cap ×N`
- [ ] GUI 买入一枚：扣款、交货、单价 9
- [ ] 卖回一枚：进收购区成交，收购价 8

服务端等效：`/steelcloud society price "bottlecapmod:copper_bottle_cap"` 应回"政府卖价 9 / 收购价 8"；`/steelcloud society price "bottlecapmod:steel_bottle_cap"` 应回"不卖 / 不收"。

### 5. 装包一致性

- [ ] 整合包 loader ≥ 0.16.10（本模组 `fabric.mod.json` 要求，低于即拒载）

### 6. 地形里的月光宝盒

- [ ] 把带瓶盖的盒子右键放成地形：方块可见、顶面图标对应该等级
- [ ] 拆掉后盒内瓶盖与容量原样掉回

服务端等效：`-Dbottlecap.terraintest=true` 只验数据完整性，渲染必须人看。

## P2 观感与文案

- [ ] 59 张瓶盖贴图 + 128×128 图标 + 盒子界面里的瓶盖大图
- [ ] 中英切换漏翻：`item.bottlecapmod.*`、`bottlecapmod.material.*`、`bottlecapmod.terrain.*`
- [ ] 瓶盖制作台右键交互：装模具、装料、空手看状态、上方漏斗补料、下方容器收货、无容器时正面摆实体

服务端等效：`-Dbottlecap.captest=true`；`/bottlecap cap info` 打印的显示名若出现原始键，就是缺 lang。

## 建议顺序

1. P0 三条（并 main 前至少过一遍）
2. P1 第 4、5 条（整包链路）
3. P2 观感
