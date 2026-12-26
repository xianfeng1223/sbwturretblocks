# NOTICE / 第三方声明

**Superb Warfare Turret Blocks**（版本 1.0.3）
Copyright (C) 2026 Superb Warfare Turret Blocks authors.

本模组按 **GNU General Public License v3.0** 发布；完整许可证见同包内的 `LICENSE`。本文件用于说明本模组依赖或引用的第三方作品。本模组是非官方附属模组，与下列项目的作者没有隶属或背书关系。

## Superb Warfare（卓越前线）

- 来源：<https://github.com/Mercurows/SuperbWarfare>
- 许可证：GNU General Public License v3.0
- 作者：Atsuishio、Roki27、Light_Quanta 及其他贡献者。
- 本模组在运行时依赖 Superb Warfare，并调用其炮塔/载具实体类与接口。
- `assets/sbwturretblocks/textures/item/` 下的炮塔图标取自 Superb Warfare 的 `vehicle_icon` 贴图；底座方块模型在运行时引用 Superb Warfare 的 `vehicle_deployer_*` 贴图。这些内容仍受 GPLv3 约束。
- Superb Warfare 的 jar 不随本模组发布，需要用户自行安装。

## Sable（可选兼容）

- 来源：<https://github.com/ryanhcode/sable>
- 许可证：PolyForm Shield License 1.0.0（许可证原文见 `SABLE-LICENSE.md`）
- Sable 是 Create: Aeronautics 使用的子结构/物理库。本模组提供可选的 Sable 兼容：当炮塔方块处于 Sable 子结构中时，让炮塔随结构移动。
- Sable 的 jar 不会被放进本模组的成品 jar，也不随本模组要求安装；未安装 Sable 时本模组仍可独立工作。
- Sable 使用 PolyForm Shield License 1.0.0；使用/分发 Sable 时请遵守该许可证，包括其关于竞争产品的限制。
- Sable Companion 的类仅用于编译，按 MIT License 使用；Sable Companion 的 jar 不随本模组发布。

## 其他运行依赖

以下作品均不随本模组的成品 jar 分发：

| 项目 | 用途 | 许可证 |
| --- | --- | --- |
| GeckoLib | SBW 实体模型/动画依赖 | MIT |
| Kotlin for Forge | SBW 的 Kotlin 运行时 | LGPL-2.1 |
| SimpleBedrockModel | SBW 的基岩版模型支持 | LGPL-3.0 |
| Minecraft / NeoForge | 游戏与加载器 | 各自许可证 |

## 本模组自己的代码

除上述署名作品外，本模组新增的 Java 代码、Mixin、方块实体与渲染代码，以及 `SableCompat` 等兼容层均为本项目编写，并按 GPLv3 发布。把本模组与第三方模组一起安装不会改变那些第三方模组自身的许可证。
