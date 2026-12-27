# QuickForge 快捷附魔台（1.20.1 Forge）

手持物品按 **V** 打开界面，自定义附魔等级、一次加多个附魔、突破等级上限，并给物品加上「无法破坏」。

> 本机位置：`G:\ModDev\quickforge`
> Gradle：`G:\ModDev\tools\gradle-8.5`
> 依赖缓存：`G:\ModDev\gradle-home`
> 一键构建：双击 `build.bat`

## 功能

- 左列 7 个常用附魔：锋利 / 保护 / 效率 / 时运 / 抢夺 / 耐久 / 经验修补
- 右列 6 行自定义附魔：填 `附魔ID` + `等级`，任意模组附魔都能写（如 `apotheosis:...`）
- 等级范围 1 ~ 32767（原版把等级存成 short，再大没意义）
- 三个开关：无法破坏 / 隐藏提示 / 清空原有附魔
- 「一键999」把左列全部填成 999
- 修改在**服务端**完成，客户端只发「要写什么」，所以多人服里没权限的玩家改不了

## 目录结构

```
quickforge/
├── build.gradle / settings.gradle / gradle.properties
├── src/main/resources/META-INF/mods.toml
├── src/main/resources/assets/quickforge/lang/{zh_cn,en_us}.json
└── src/main/java/com/quickforge/
    ├── QuickForge.java                 入口
    ├── client/
    │   ├── ClientSetup.java            注册快捷键、监听按键
    │   ├── KeyBindings.java            默认 V
    │   └── QuickForgeScreen.java       ★ 整个界面（换版本时几乎不用改）
    ├── network/
    │   ├── QuickForgeNetwork.java      数据包通道
    │   └── ApplyPacket.java            客户端 -> 服务端：附魔表 + 开关
    └── server/
        └── ItemEditor.java             ★ 物品修改层（换版本要重写的部分）
```

★ 标记的两个文件是核心。`QuickForgeScreen` 与版本无关；`ItemEditor` 才是每个 MC 版本要重写的约 60 行。

## 构建

需要 **JDK 17**（你已经有了）和 **Gradle 8.x**。

```bash
# 方式一：装一个 Gradle（推荐 8.5），然后
cd quickforge
gradle build

# 方式二：用 IntelliJ IDEA 直接打开这个文件夹，右侧 Gradle 面板点 build
```

产物在 `build/libs/quickforge-1.20.1-1.0.0.jar`，丢进 `mods` 即可。

首次构建会下载 Forge MDK、MCP 映射和 Minecraft 反编译产物，**约 1GB**，都在 Gradle 缓存里。想把它放到 G 盘（不占系统盘）：

```bash
set GRADLE_USER_HOME=G:\PCL\gradle-home
gradle build
```

`gradle.properties` 里已经注释好这一项，取消注释同理。

## 触发条件与限制

- 只有**主手、不可堆叠**的物品能改（工具、武器、护甲、盾牌）；一叠 64 个的方块会被拒绝，避免一次改整堆
- 需要权限等级 2（单人存档开作弊 / 服务器 OP）
- 锋利 999 的实际伤害不是线性 999 倍：原版每条附魔等级都单独算一遍加成，会非常离谱但也可能被攻击力属性上限截断
- 写进去的附魔 ID 必须是真实存在的，写错不会崩档，只是在物品上显示为无效果

## 多版本移植说明

一个 jar 覆盖 1.7~1.21 做不到，因为附魔的存储方式改过三次、加载器也分成两套。实际做法是同一套 GUI 代码 + 不同分支的 `ItemEditor`：

| 版本 | 附魔存储 | GUI 基类 | 网络 | 备注 |
|---|---|---|---|---|
| 1.7.10 | NBT `ench` 列表，id 是**数字 short** | GuiScreen | SimpleNetworkWrapper | MCP 映射 |
| 1.12.2 | 同上（数字 id） | GuiScreen | SimpleNetworkWrapper | `Enchantment.getEnchantmentID` |
| 1.16.5 | `Enchantments`，id 变**字符串** | Screen | SimpleChannel | 与本项目结构一致 |
| 1.18.2 / 1.19.2 | 同上 | Screen | SimpleChannel | 只改映射名 |
| **1.20.1** | 同上 | Screen | SimpleChannel | **本项目** |
| 1.20.6 / 1.21 | `enchantments` **数据组件**，`unbreakable={}` | Screen | SimpleChannel / NeoForge | 要换 DataComponents API |

移植顺序建议：先复制整个项目，改 `build.gradle` 的 `minecraft { }` 块和 `mods.toml` 的版本范围，然后只重写 `ItemEditor.apply()`。
