<p align="center">
  <img src="icon.png" width="160" alt="QuickForge icon">
</p>

<h1 align="center">QuickForge 快捷附魔台</h1>

<p align="center">Minecraft <b>1.20.1 Forge</b> 可视化模组：附魔、耐久、药水效果，一个面板全搞定。</p>

手持物品按 **V** 打开界面（可在按键绑定里修改）。所有操作在服务端执行并校验权限等级 2（单人存档需开启作弊 / 服务器 OP），客户端只发送“要写什么”。

## 功能

### 物品页 · 附魔
- **按手持物品自动筛选**：顶部两个页签，「适用附魔」只列能附到当前物品上的附魔（剑 / 镐 / 靴子 / 书各自不同，由原版 `canEnchant` 判定），「全部附魔」列出所有已注册附魔（含模组附魔），不适用的灰显但仍可写入
- **等级自定义**：1 ~ 32767（NBT `lvl` 为 short），一次可写多种附魔，突破原版等级上限
- **冲突检测**：基于原版 `Enchantment.isCompatibleWith`，发现互斥组合（如三叉戟的忠诚 / 激流 / 引雷，剑的锋利 / 亡灵杀手，时运 / 精准采集，经验修补 / 无限）会弹出红色确认弹窗，可「仍然附魔」或「返回修改」（已填数值不丢）
- **开关**：无法破坏 / 隐藏提示 / 清空原有附魔
- **特殊模式**：解除“只能修改不可堆叠物品”的限制，任意物品、整叠物品都能改；附魔书自动写入 `StoredEnchantments`；`RepairCost` 清零（避免铁砧“过于昂贵”）
- **耐久**（特殊模式下可编辑）：显示当前物品的 `剩余 / 总耐久 / 已用`，填写想要的剩余耐久后应用即可（写入原版 `Damage` 字段），没有耐久的物品会提示

### 药水效果页
- 列出游戏内全部状态效果，每行填写等级 **1 ~ 255**
- **目标玩家**：填在线玩家名，留空 = 自己
- **持续时间**：1 ~ 1000000 秒，或勾选「无限」
- **粒子效果**：可开关（对应原版 `hideParticles`）
- 「清除效果」：清空目标玩家的全部状态效果（带二次确认）

### 通用
- **搜索框**：按中文名或注册名过滤（「夜视」/ `night_vision`），三个页签通用；过滤只隐藏不匹配行，已填数值保留
- **滚动条**：可按住拖动，也可用鼠标滚轮
- 面板尺寸自适应窗口，列表不重叠不裁切

## 安装

1. 从 [Releases](../../releases) 下载最新的 `quickforge-1.20.1-1.0.0.jar`
2. 放入 `.minecraft/mods`（版本隔离时为 `versions/<版本>/mods`）
3. 需要 Minecraft **1.20.1** + Forge **47.x**，Java 17

## 构建

本机环境：Gradle 8.5（`G:\ModDev\tools\gradle-8.5`）、依赖缓存（`G:\ModDev\gradle-home`）。

```bash
cd G:\ModDev\quickforge
GRADLE_USER_HOME=/g/ModDev/gradle-home /g/ModDev/tools/gradle-8.5/bin/gradle build --no-daemon --console=plain
```

或直接双击 `build.bat`。产物在 `build/libs/quickforge-1.20.1-1.0.0.jar`。

## 目录结构

```
quickforge/
├── build.gradle / settings.gradle / gradle.properties / build.bat
├── icon.png                              仓库展示图（256x256）
└── src/main/
    ├── resources/
    │   ├── META-INF/mods.toml            模组元数据（logoFile = quickforge_icon.png）
    │   ├── pack.mcmeta                   资源包元数据（缺了语言文件不加载）
    │   ├── quickforge_icon.png           模组图标（256x256）
    │   └── assets/quickforge/lang/       中文 / 英文语言文件
    └── java/com/quickforge/
        ├── QuickForge.java               模组入口
        ├── client/
        │   ├── ClientSetup.java          注册快捷键
        │   ├── KeyBindings.java          默认 V
        │   ├── QuickForgeScreen.java     主界面（三页签 + 搜索 + 耐久 + 药水）
        │   ├── ConflictScreen.java       附魔冲突确认弹窗
        │   └── ConfirmActionScreen.java  清除操作确认弹窗
        ├── network/
        │   ├── QuickForgeNetwork.java    数据包通道
        │   ├── ApplyPacket.java          物品修改请求
        │   └── EffectPacket.java         药水效果请求
        └── server/
            ├── ItemEditor.java           物品修改层（附魔 / 无法破坏 / 耐久）
            └── EffectEditor.java         状态效果施加与清除
```

## 说明文档

更详细的操作步骤、生效范围、常见问题见 [特殊模式使用说明.md](特殊模式使用说明.md)。

## 多版本移植备注

一个 jar 覆盖 1.7~1.21 不现实（附魔存储格式改过三次、加载器也分 Forge / Fabric / NeoForge）。移植时 GUI 与网络层基本可直接复用，主要重写 `server/ItemEditor` 与 `EffectEditor`：

| 版本 | 附魔存储 | 备注 |
|---|---|---|
| 1.7.10 / 1.12.2 | NBT `ench` 列表，id 为数字 short | MCP 映射 |
| 1.16.5 ~ 1.20.1 | `Enchantments`，字符串 id | 本项目（1.20.1 Forge） |
| 1.20.6 / 1.21 | `enchantments` 数据组件 | 需改用 DataComponents API |

## License

MIT
