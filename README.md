# Superb Warfare Turret Blocks / 卓越前线：炮塔方块

NeoForge 1.21.1 附属模组：把 **Superb Warfare（卓越前线）** 的炮塔集装箱在“展开”时改为放置一个**方块**，而不是生成真实炮塔实体。方块内部继续运行原炮塔的逻辑，并且可以载人，让你坐进炮塔用原版 SBW 的乘员操控、瞄准和开火。安装在 **Create: Aeronautics（机械动力：航空学）** 的结构上时，炮塔会随结构一起移动。

## 环境

| 项目 | 版本 |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.203+（开发时使用 21.1.262） |
| Superb Warfare | 0.8.9.2+ |
| GeckoLib | 4.7.0+（开发时使用 4.9.3） |
| Sable（Create: Aeronautics 的物理/子结构库） | 可选；建议 2.0.6+（已用 2.0.6 测试） |
| 本模组 | 1.0.3 |

## 支持范围

会把以下固定炮塔的 **集装箱物品** 展开流程替换为炮塔方块：

- 激光防御塔（`superbwarfare:laser_tower`）
- H/PJ-11 近防炮（`superbwarfare:hpj_11`）
- 波能塔（`superbwarfare:waveforce_tower`）
- 5''/54 Mk42（`superbwarfare:mk_42`）
- 138.6mm50 Mle1934 R1938（`superbwarfare:mle_1934`）
- 130mm/58 BL-132（`superbwarfare:bl_132`）
- 歼灭者能量炮（`superbwarfare:annihilator`）

不包含 63 式火箭炮、TOW 反坦克导弹和迫击炮（它们依赖乘员操作或手动装填/组装，不属于固定炮塔）。其他非炮塔集装箱保持原样。

## 安装

把 `build/libs/sbwturretblocks-1.0.3.jar` 放进 Minecraft 实例的 `mods/` 文件夹，与 Superb Warfare、GeckoLib 及其依赖一起启动即可。要让炮塔随 Create: Aeronautics 结构移动，还需要安装对应的 Sable（Create: Aeronautics 本身也依赖它）；不安装 Sable 时模组其余功能照常工作。

## 使用方法

1. 把炮塔集装箱像平常一样放在地上。
2. 手持卓越前线的**撬棍**，右键容器展开。现在会放置对应的炮塔方块，而不是生成实体。
3. **不潜行 + 空手右键方块**：乘坐炮塔。有座位的型号（如 Mk42、Mle1934、BL-132、歼灭者；具体以 SBW 原版座位数据为准）会像原实体一样载人，玩家可使用 SBW 原版的乘员视角、瞄准和开火控制。没有座位的型号（如激光防御塔、波能塔）保持原版行为，不能乘坐。
4. 潜行 + 空手右键方块：
   - 自动炮塔（激光防御塔、H/PJ-11、波能塔）：沿用原版的“认领并开关”交互。
   - 大型火炮（Mk42、Mle1934、BL-132、歼灭者）：认领炮塔并开关**自动炮击模式**；开启后自动攻击范围内的敌对生物。玩家乘坐时自动模式不接管，由乘员手动操控。
5. 潜行 + **撬棍**右键方块：打包回卓越前线的集装箱物品，并保留炮塔的 NBT 状态（能量、弹药、主人等）。有乘员时不能打包。
6. 潜行 + 手持物品右键方块：
   - 手持该炮塔可用的弹药：为火炮装填一门弹药（从玩家背包按 SBW 的弹药类型消耗）。
   - 手持任何带 NeoForge 物品能量能力的物品（例如电池）：把能量充入炮塔。
7. 直接破坏方块：掉落带完整 NBT 的炮塔方块物品，重新放置会恢复状态。
8. 用 **Create: Aeronautics** 把炮塔方块组装进航空学结构（Sable 子结构）后，炮塔会自动随结构平移和水平旋转；有座位的炮塔仍可登乘操控。由于此时原版 SBW 实体需要真实存在，玩家在实体上做潜行交互时，本模组会把“潜行 + 撬棍打包”“潜行 + 空手认领/自动模式”“潜行 + 弹药/能量物品补给”转交给对应的炮塔方块；非潜行空手交互仍按原版 SBW 登乘。

创造模式物品栏中有独立的“卓越前线：炮塔方块”分类，可以直接取出七种炮塔方块。

## 实现方式

- 每个炮塔在 `sbwturretblocks:turret` 方块实体中保存原 SBW 实体的 NBT。
- 无人乘坐时，服务端方块实体刻会创建并刻一个**不加入世界**的原 SBW 炮塔实体；原版的索敌、瞄准、开火、能量、弹药和装填逻辑继续在它上面运行，世界中不存在真实的炮塔实体。
- **载人时**，为了让 SBW 原版的座位、乘员输入和武器控制生效，同一个炮塔实体会被临时加入世界并固定在方块位置；玩家全部下车后它立刻被移除，方块恢复纯虚拟状态。该临时实体会被打上“不保存”标记，世界存档只保存方块实体里的炮塔 NBT，读档后不会出现重复实体。
- **在 Sable / Create: Aeronautics 子结构中时**，炮塔实体会以真实 SBW 实体的形式存在，并使用 Sable 的实体追踪记录它在子结构中的局部位置；方块实体每刻根据子结构的世界变换更新实体位置和水平朝向。与载人时一样，该真实实体不写入存档，炮塔状态始终保存在方块实体中。子结构被移除或方块实体不再存在时，模组会自动清理残留的真实实体。
- 客户端渲染方块实体时，无人乘坐且不在移动结构上时用 SBW 注册的实体渲染器绘制一个只用于显示的客户端实体；有乘员或在 Sable 子结构上时改由原版实体渲染器绘制真实实体，方块渲染器不会重复绘制。
- 炮塔模型使用 SBW 原始模型，并**保持与原实体完全相同的渲染尺寸**；方块本身带有一个小型金属底座模型。
- 自动炮塔沿用 SBW 原版的 `AutoAimableEntity` AI。Mk42、Mle1934、BL-132 和歼灭者原本需要乘员操作，本模组为它们补充了自动索敌/开火模式。
- Mk42、Mle1934、BL-132 按原版逻辑消耗炮弹，并在炮弹耗尽后停止开火，直到补充弹药；歼灭者消耗能量。

## 已知限制

- 大型火炮的自动模式只攻击敌对生物（不主动攻击玩家；TDM/队伍逻辑没有完整移植）。玩家乘坐时使用 SBW 原版乘员控制，自动模式暂停接管。
- 乘坐状态或 Sable 结构上的临时真实实体不写入世界存档：服务器重启/重新读档后炮塔方块仍保留全部状态，但玩家需要重新右键乘坐；Sable 结构上的炮塔会从方块 NBT 自动重建真实实体。
- 本模组的 Sable 联动使用 Sable 2.0.6 的实体追踪接口；Sable 本身是侵入性很强的底层库，与其他移动结构类模组混用时可能受其兼容性影响。
- 随 Sable 结构移动时，当前会同步结构的位置和水平朝向（偏航）；船体俯仰/横滚不会通过 SBW 实体自身的姿态完整传递，这是 SBW 实体渲染姿态的限制。
- 炮塔方块本身仍只占一个方块格（碰撞/选中箱为 1×1），但模型按原实体大小渲染，因此大型炮塔（激光防御塔以外的基本都会）会明显超出单格范围；炮口/弹道坐标也与原实体一致，不再有缩放导致的偏差。
- 自动炮塔仍需要先被认领并处于激活状态才会索敌；炮塔仍需要能量或弹药才能开火。
- 方块状态下可以直接用“潜行 + 弹药/能量物品右键”补充，不需要先打包回集装箱或卸载模组。

## 构建

项目在本地编译时需要 Superb Warfare、GeckoLib、SimpleBedrockModel、Kotlin for Forge，以及可选的 Sable / Sable Companion 的 jar（运行时不会把这些 jar 打进模组）。这些第三方 jar 的清单、来源和许可证见 `libs/README.md`；**公开发布的源码包默认不包含这些第三方 jar**，需要按清单自行放入 `libs/`。本地工作目录中若已有这些 jar，可以直接构建。

```powershell
# JDK 21 可用；如果系统同时提供 JDK 25，构建脚本会自动用它执行 compileJava，
# 以规避 NFRT 的 ECJ 产物在很新的 JDK 21 javac 上触发的 classfile 解析问题。
gradle build --init-script gradle/neoforge-mirror.gradle
```

- 镜像脚本是可选的：它只把 `maven.neoforged.net` 重写到官方 ForgeCDN 镜像，适用于访问 NeoForged Maven 不稳定的网络。如果官方 Maven 可直连，可以省略 `--init-script`。
- `neoFormRuntime.useEclipseCompiler = true` 用于绕过 NFRT 2.0.31 + JDK 21.0.13 对 `package-info.java` 的诊断问题。
- 产物在 `build/libs/sbwturretblocks-1.0.3.jar`。

## 许可

- 本模组代码按 **GNU General Public License v3.0** 发布，见 `LICENSE`。第三方作品署名见 `NOTICE.md`；构建出的成品 jar 内也包含 `LICENSE` 和 `NOTICE.md`。
- 运行时依赖 Superb Warfare（GPLv3，<https://github.com/Mercurows/SuperbWarfare>），并引用其实体类和部分贴图（炮塔图标来自其 `vehicle_icon` 贴图）。
- GeckoLib、SimpleBedrockModel、Kotlin for Forge 属于各自作者。
- Sable 及其 Sable Companion 仅作为可选的编译/联动依赖，未打进本模组 jar；Sable 采用 PolyForm Shield License 1.0.0（<https://github.com/ryanhcode/sable>）。

