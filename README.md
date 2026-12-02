# zwSelene TV

**面向 Android TV / 电视大屏的 Selene TV 版本与持续优化项目。**

本项目基于开源项目 [MoonTechLab/Selene-TV-source](https://github.com/MoonTechLab/Selene-TV-source) 进行维护和个性化改进，重点围绕电视大屏使用体验进行适配与问题修复，让用户可以通过遥控器或鼠标更方便地浏览内容、选择播放源和观看视频。

## 项目简介

zwSelene TV 是一个 Android TV 方向的影音播放应用源码项目。项目在保留 Selene TV 原有功能与设计思路的基础上，持续进行电视端交互优化、播放器体验调整、稳定性修复以及构建流程维护。

本仓库主要用于源码维护、功能改进、问题跟踪和测试版本构建。功能会随着开发和实际设备测试持续调整，具体以仓库当前代码及对应版本为准。

## 主要方向

- **电视大屏适配**：优化电视界面布局与焦点操作，兼顾遥控器和鼠标使用场景。
- **内容浏览与播放**：围绕影视内容搜索、详情查看、播放源选择和视频播放等流程持续完善体验。
- **播放器交互优化**：持续改进播放控制、详情面板、选集、换源、倍速、画面比例等操作。
- **直播体验改进**：针对直播频道浏览、频道切换及播放控制进行适配和问题修复。
- **观看体验增强**：根据版本实现情况，持续完善弹幕、播放记录、收藏等相关体验。
- **稳定性与兼容性**：针对电视设备上的崩溃、网络请求、焦点和点击响应等问题进行排查与修复。
- **自动化构建**：通过 GitHub Actions 维护测试构建和版本发布流程，便于获取安装包及验证修改。

> 说明：以上为项目持续维护的功能方向，并不代表每项功能在所有版本、设备或播放源上都保证可用。请以实际发布版本和设备测试结果为准。

## 获取测试版本

测试版由 GitHub Actions 自动构建：

- [查看测试构建记录](https://github.com/qqzwqq/zwSelene-TV-source/actions/workflows/tv-test-build.yml)
- [查看正式版本构建记录](https://github.com/qqzwqq/zwSelene-TV-source/actions/workflows/tv-release.yml)
- [查看项目 Releases](https://github.com/qqzwqq/zwSelene-TV-source/releases)

进入对应的构建记录，在成功完成的任务中下载 Artifacts。测试构建主要用于验证新功能和修复，不等同于正式稳定版本。

## 本地构建

项目使用 Android Gradle 构建体系，主要源码位于 `app/` 目录。

1. 使用 Android Studio 打开本项目。
2. 安装项目所需的 Android SDK，并配置 JDK 17。
3. 等待 Gradle 同步完成。
4. 根据需要运行或构建 APK。

也可以在项目根目录使用 Gradle Wrapper 执行构建（具体任务以当前 Gradle 配置为准）：

```bash
./gradlew assembleDebug
```

Windows 环境可使用：

```powershell
.\gradlew.bat assembleDebug
```

## 问题反馈

如果遇到问题，建议反馈时尽量附上：

- 应用版本或对应的 GitHub Actions 构建链接；
- 电视/盒子型号及 Android 系统版本；
- 问题出现的具体页面和操作步骤；
- 截图、录屏或相关日志。

尤其欢迎反馈遥控器方向键、确认键、鼠标点击、播放控制和电视大屏布局方面的问题，这些信息有助于定位设备相关问题。

## 项目来源与致谢

本项目基于 [MoonTechLab/Selene-TV-source](https://github.com/MoonTechLab/Selene-TV-source) 进行后续维护与改进。感谢原项目开发者及相关开源组件的贡献。

项目中使用的第三方组件及其许可信息，请以源码目录中的许可证文件和各组件原始许可为准。

---

**项目仓库：** https://github.com/qqzwqq/zwSelene-TV-source
