# 构建与运行

## 1. 环境

| 用途 | 版本 | 说明 |
| --- | --- | --- |
| Gradle / Loom 自身 | **JDK 25** | `loom_version=1.19-SNAPSHOT` 的快照依赖要求运行时 JVM ≥ 25 |
| 产物字节码 | **Java 17** | `build.gradle` 里固定 `options.release = 17` |
| Minecraft | 1.20.1 | `gradle.properties` 的 `minecraft_version` |
| Fabric Loader（模组声明） | `>=0.20.1` | `fabric.mod.json` 的 `depends`，低于此版本 loader 直接拒载 |
| Fabric API | `0.92.6+1.20.1` | |

整合包里装本模组时，loader 必须统一到 0.20.1 或更高。低于它时症状是启动器报依赖不满足、模组不加载。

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

## 3. 自检

三个开关都是 `JAVA_TOOL_OPTIONS` 系统属性，跑完**自动关服**（`SelfTestExit`），避免残留进程占 Gradle 缓存锁：

```bash
JAVA_TOOL_OPTIONS="-Dbottlecap.boxtest=true"     ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.captest=true"     ./gradlew runServer
JAVA_TOOL_OPTIONS="-Dbottlecap.terraintest=true" ./gradlew runServer
```

日志前缀分别是 `[boxtest]` / `[captest]` / `[terraintest]`，逐项 `PASS`/`FAIL`，最后一行为失败计数。

## 4. 常见坑

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| `Permission denied: ./gradlew` | 文件执行位丢失（`git reset --hard` 后常见） | `chmod +x gradlew` |
| 卡在 `Waiting for locks` / 构建莫名失败 | 上一次 `kill -9` 掉的服务端 JVM 留下锁 | 按 PID 杀掉残留 JVM 后重试；不要用 `pkill -f fabric-server-launch`（会误杀自己的 shell） |
| 客户端起不来、卡在 `downloadAssets` | 离线 / 网络受限 | 联网后重试，首次约 20 分钟 |
| 自检跑完服务端不退出 | 老版本没有 `SelfTestExit` | 升级到含 `SelfTestExit` 的版本 |

## 5. 发版

版本号规则、递增时机、发版清单见 `VERSIONING.md`。构建出的 jar 只依赖 Fabric API，不含任何内嵌第三方模组。
