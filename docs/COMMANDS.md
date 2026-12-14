# 命令参考

本模组全部命令的唯一权威清单。README 不再存命令表，改这里维护；新增或改动命令时，先改本文件，再改 README 更新记录。

所有命令都挂在同一个根 `/bottlecap` 下，按分区组织：

```
/bottlecap
├── box        月光宝盒（5 条）
└── cap        瓶盖自身诊断（1 条）
```

## 0. 通用规则

| 项 | 说明 |
| --- | --- |
| 根命令 | `/bottlecap`，自身不带执行逻辑，只拼子树（`BottleCapCommand`） |
| 执行者 | **必须是有实体的玩家**；从命令方块或控制台执行会因 `getPlayerOrException()` 直接失败 |
| 权限等级 | 代码里没有 `requires(...)`，**任何玩家都能用**，不限于 OP |
| 手持物校验 | `box` 系列读主手，主手不是月光宝盒时回退副手；`cap info` **只看主手** |
| 空手 / 拿错东西 | 返回 0 并输出 `手上没有月光宝盒 / No moonlight box in hand` 或 `主手不是瓶盖 / Main hand is not a bottle cap` |
| 反馈语言 | 成功与失败都是中英双语一行 |
| 返回值 | 成功时返回实际处理的数量（个别固定返回 1），失败返回 0；方便在命令方块里做条件判断 |
| 等价性 | `box` 的每条都调玩家 GUI 用的同一份代码，不是另写一套绕过校验的捷径 |

## 1. `/bottlecap box`

月光宝盒的 5 条调试命令。共同前提：主手或副手拿着月光宝盒。

### 1.1 `/bottlecap box open`

| 项 | 内容 |
| --- | --- |
| 作用 | 为执行者打开月光宝盒界面 |
| 参数 | 无 |
| 等价操作 | 手持月光宝盒按 E（服务端侧走同一个 `MoonlightBoxOpener#open`） |
| 成功反馈 | `已为 <玩家> 打开月光宝盒界面（容量 <N>，行数 <行>） / Opened ...` |
| 返回 | 1 |
| 用途 | 验证 E 键链路是否只在客户端那一环出问题：命令能开、E 键不能开 → 问题在客户端按键分发 |

### 1.2 `/bottlecap box dump`

| 项 | 内容 |
| --- | --- |
| 作用 | 只读地列出盒子容量、行数与已存内容 |
| 参数 | 无 |
| 等价操作 | 打开盒子界面肉眼数格子 |
| 输出 | 第一行 `容量 <N> / <行> 行，已存 <M> 枚`，随后每个非空槽位一行 `[<slot>] <物品名>` |
| 返回 | 已存枚数 |
| 用途 | 不开 GUI 就能核对 NBT 里的内容与顺序；`put` / `take` 之后拿它验收 |

### 1.3 `/bottlecap box put <count>`

| 项 | 内容 |
| --- | --- |
| 作用 | 从背包（含快捷栏）把瓶盖按 shift 逻辑搬进盒子 |
| 参数 | `count`：整数 1～63，本次最多搬几枚；实际受盒子剩余空间与等级跨度限制 |
| 等价操作 | 在背包界面 shift 点击瓶盖（走 `MoonlightBoxMenu#quickMoveStack`） |
| 成功反馈 | `存入 <n> 枚，当前 <已存>/<容量> / Stored <n>, now ...` |
| 返回 | 实际存入枚数 |
| 注意 | 等级超过「盒子等级 + 2」的瓶盖不会被搬进去，此时返回 0 或小于 count |

### 1.4 `/bottlecap box take <slot> [count]`

| 项 | 内容 |
| --- | --- |
| 作用 | 把指定槽位里的瓶盖取回背包 |
| 参数 | `slot`：整数 0～62（0 基，与 `dump` 打印的槽号一致）；`count`：整数 1～63，默认 1 |
| 等价操作 | 在盒子界面上把该格的瓶盖拖出来（走 `MoonlightBoxStorage#extractOne`） |
| 成功反馈 | `取出 <n> 枚，当前 <已存>/<容量> / Took <n>, now ...` |
| 失败反馈 | 槽位为空：`槽位 <slot> 是空的 / Slot <slot> is empty` |
| 返回 | 实际取出枚数 |
| 注意 | 只取一个槽位，不影响其它槽位；背包满了物品走 `placeItemBackInInventory`，可能落到地上 |

### 1.5 `/bottlecap box moveall`

| 项 | 内容 |
| --- | --- |
| 作用 | 把盒子里的内容全部倒回背包 |
| 参数 | 无 |
| 等价操作 | 在盒子界面 shift 一件件往外拿（同样走 `quickMoveStack`，方向相反） |
| 成功反馈 | `倒出 <n> 枚，盒子剩 <已存>/<容量> / Emptied <n>, box now ...` |
| 返回 | 倒出枚数 |
| 注意 | 背包空间不足时剩余部分留在盒子里，`盒子剩` 不为 0 就是没倒完 |

## 2. `/bottlecap cap`

### 2.1 `/bottlecap cap info`

| 项 | 内容 |
| --- | --- |
| 作用 | 打印主手瓶盖的材质、标签、来源 NBT 与最终显示名 |
| 参数 | 无 |
| 等价操作 | 看物品提示与名字；命令多给材质 key、标签、`SourceMod` 原始值与解析结果 |
| 输出 | 第一行 `材质 <key>，标签 <tag>，NBT 来源 <raw|无>，解析 <resolved|无>`；第二行 `显示名 <名字>` |
| 返回 | 1（不是瓶盖返回 0） |
| 注意 | 只读主手，拿在副手会报「主手不是瓶盖」；读的是与 `getName` 同一段逻辑，所以显示名与背包里一致 |
| 用途 | 排查「来源后缀丢失 / 后缀写错命名空间 / 老物品没有 NBT」这类问题（规则见 `docs/CAPS.md` 6） |

## 3. 相关但不属于本模组的命令

`/steelcloud` 由钢云纪元提供，这里只用于验收兼容层，不在本模组注册：

| 命令 | 用途 |
| --- | --- |
| `/steelcloud society price "<物品id>"` | 查某个瓶盖在政府柜台的卖价与收购价 |

物品 id 必须带引号（对方参数是 `StringArgumentType.string()`），例如：

```text
/steelcloud society price "bottlecapmod:copper_bottle_cap"
```

预期 `卖价 9 / 收购价 8`；`steel` / `diamond` / `netherite` / `lead` 瓶盖应回 `不卖 / 不收`。完整验收见 `docs/TRADE.md` 4。

## 4. 按键（不是命令）

这些操作没有命令形式，只能客户端做，验收时用上表的命令做服务端对照：

| 操作 | 说明 | 文档 |
| --- | --- | --- |
| 手持月光宝盒按 E | 开盒界面；与 `box open` 等价 | `docs/BOX.md` 3 |
| 准星指空气长按右键 | 蓄力弹射；无等价命令 | `docs/CAPS.md` 2 |
| 准星指方块右键 | 放置一枚瓶盖；无等价命令 | `docs/CAPS.md` 2 |
| 光标拿瓶盖 / 拿盒子互相点击 | 四种快捷交互；与 `box put` / `box take` 部分对应 | `docs/BOX.md` 3 |
| 潜行 + 右键地形 | 新开一格而不是叠放 | `docs/TERRAIN.md` 3 |

## 5. 服务端自检（启动参数，不是游戏内命令）

四条自检走 JVM 属性、跑完自动关服，详见 `docs/BUILD.md` 3：

```bash
JAVA_TOOL_OPTIONS="-Dbottlecap.boxtest=true"     ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.captest=true"     ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.terraintest=true" ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.phystest=true"     ./gradlew runServer
```

**命令反馈文案**（2026-12-14 起）全部走 lang 键 `bottlecapmod.command.*`，客户端按自己的语言显示，不再拼中英双语长串；键位于 `assets/bottlecapmod/lang/{zh_cn,en_us}.json`。

`boxtest` 就是把这 5 条 `box` 命令按「空手拒绝 → 存入 → 装满即拒 → 跨级拒绝 → 取指定槽位 → 倒空 → 扩容搬 NBT」的顺序跑一遍。

## 6. 维护

- 新增命令 → 本文件加一张表 + 在 `docs/STATUS.md` 对应链路补一行；
- 改参数范围 → 本文件与命令实现（`BoxCommand` / `CapCommand`）同一次提交；
- README 只保留指向本文件的一行，不再放命令表。