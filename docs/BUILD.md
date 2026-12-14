# 构建与运行

## 1. 环境

| 用途 | 版本 | 说明 |
| --- | --- | --- |
| Gradle / Loom 自身 | **JDK 25** | `loom_version=1.19.7`（已钉版本）要求运行时 JVM ≥ 25 |
| 产物字节码 | **Java 17** | `build.gradle` 里固定 `options.release = 17` |
| Minecraft | 1.20.1 | `gradle.properties` 的 `minecraft_version` |
| Fabric Loader（模组声明） | `>=0.16.10` | `fabric.mod.json` 的 `depends`，低于此版本 loader 直接拒载；与钢云纪元 / 彩虹市统一口径 |
| Fabric API | `0.92.2+1.20.1` | 0.92.6 起要求 loader ≥ 0.16.10，与低版本下界冲突，故停在 0.92.2 |

整合包里装本模组时，loader 需 0.16.10 或更高。低于它时症状是启动器报依赖不满足、模组不加载。

loader 下界原则：**尽可能支持低版本，确有需求才抬到高版本**（详见 README「版本兼容原则」）。

## 2. 常用命令

```bash
./gradlew build          # 产物 build/libs/bottlecapmod-1.0.0.jar
./gradlew runServer      # 开发服务端，跑自检用这个
./gradlew runClient      # 开发客户端
```

指定 JDK：

```bash
JAVA_HOME=/path/to/jdk25 ./gradlew build --offline --no-daemon
```

`--offline` 只在本机依赖已缓存时可用；`runClient` 首次需要下载约 3600 个资源文件，离线必然失败。

`runServer` / `runClient` 由 `build.gradle` 的 Java 17 toolchain 启动游戏进程（构建本身仍跑 JDK 25）：低版本 loader 自带的 Mixin 0.8.5 读不了 JDK 25 的类文件版本，直接在 JDK 25 上启动会 `ClassNotFoundException: java.lang.System`。
本机没装 JDK 17 时 Gradle 会报 "No matching toolchain"，此时用 `-Dorg.gradle.java.installations.paths=<jdk17 目录>` 指定，或在 `~/.gradle/gradle.properties` 里配 `org.gradle.java.installations.paths`。

## 3. 自检

四个开关都是 `JAVA_TOOL_OPTIONS` 系统属性，跑完**自动关服**（`SelfTestExit`），避免残留进程占 Gradle 缓存锁：

```bash
JAVA_TOOL_OPTIONS="-Dbottlecap.boxtest=true"     ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.captest=true"     ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.terraintest=true" ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.phystest=true"     ./gradlew runServer
```

日志前缀分别是 `[boxtest]` / `[captest]` / `[terraintest]` / `[phystest]`。`phystest` 在一条 60 格地台上跑「地面材质 × 点击高度」组合（草方块 / 冰 / 粘液块 / 空中，中点与下沿），打印水平位移 `distance`、`maxRise`、`settleTick`：满蓄力草方块应约 5 格、点下沿顶点约 1.5 格。同一开关还会跑三组非物理检查：`cap-plastic/cap-copper/cap-gold`（等级越高距离越短）、`motion-roundtrip`（NBT 往返后速度差必须为 0）、`relaunch`（飞行中反向再弹仍 FLYING）、`weapon-hit` / `barehit`（剑弹射铜盖约 0.71、空手 0.00）。前两者逐项 `PASS`/`FAIL` 并以失败计数收尾；地形自检只打印 `result=SUCCESS/FAIL`、`Parts` 明细与容量对齐结果，**不做断言**。

## 3.1 语言自检（客户端日志）

`runClient` / 正式客户端启动后日志里会出现 `[langcheck]` 行：先是 `active language = <语言代码>`，
然后逐个打印抽查键在当前语言下真正渲染出的字符串，最后是从 jar 里数出来的 `zh_cn` / `en_us` 键数。
判断规则：

- 名字显示英文但 `active language = en_us` → 客户端语言就是英文，去「选项 → 语言」换成简体中文；
- `active language = zh_cn` 却渲染成原始键名 → 该键没进语言表；
- `packaged lang keys: zh_cn=-1` → lang 没打进 jar。

## 4. 常见坑

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| `Permission denied: ./gradlew` | 文件执行位丢失（`git reset --hard` 后常见） | `chmod +x gradlew` |
| 卡在 `Waiting for locks` / 构建莫名失败 | 上一次 `kill -9` 掉的服务端 JVM 留下锁 | 按 PID 杀掉残留 JVM 后重试；不要用 `pkill -f fabric-server-launch`（会误杀自己的 shell） |
| 客户端起不来、卡在 `downloadAssets` | 离线 / 网络受限 | 联网后重试，首次约 20 分钟 |
| 自检跑完服务端不退出 | 老版本没有 `SelfTestExit` | 升级到含 `SelfTestExit` 的版本 |

## 5. 发版

版本号规则、递增时机、发版清单见 `VERSIONING.md`。构建出的 jar 只依赖 Fabric API，不含任何内嵌第三方模组。
