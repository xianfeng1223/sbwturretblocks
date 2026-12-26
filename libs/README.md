# 本地编译依赖

本目录中的第三方 jar 仅用于离线编译和开发运行，**不会被打进本模组的成品 jar**。公开发布的源码包默认不包含这些第三方 jar（`*.jar` 已被 `.gitignore` 忽略）；需要从源码重新构建时，请按下表把对应文件放回本目录。

| 文件名 | 来源 | 许可证 |
| --- | --- | --- |
| `superbwarfare-0.8.9.2-mc1.21.1.jar` | Superb Warfare 0.8.9.2（<https://github.com/Mercurows/SuperbWarfare>） | GPLv3 |
| `geckolib-neoforge-1.21.1-4.9.3.jar` | GeckoLib 4.9.3（<https://github.com/bernie-g/geckolib>） | MIT |
| `SimpleBedrockModel-2.5.1.1-neoforge-mc1.21.1.jar` | SimpleBedrockModel 2.5.1.1 | LGPL-3.0 |
| `kotlinforforge-5.12.0-all.jar` | Kotlin for Forge 5.12.0（<https://github.com/thedarkcolour/KotlinForForge>） | LGPL-2.1 |
| `sable-neoforge-1.21.1-2.0.6.jar` | Sable 2.0.6（<https://github.com/ryanhcode/sable>，可选编译依赖） | PolyForm Shield 1.0.0 |
| `sable-companion-common-1.21.1-1.6.0.jar` | Sable Companion 1.6.0（Sable 的嵌套库，可选编译依赖） | MIT |

Sable 的许可证原文见同目录的 `SABLE-LICENSE.md`。Sable Companion 的类可以从 Sable 的 jar 内 `META-INF/jarjar/` 中找到，也可以从其源码/Maven 制品中获取；其许可证原文可从 <https://github.com/ryanhcode/sable-companion> 获取。
