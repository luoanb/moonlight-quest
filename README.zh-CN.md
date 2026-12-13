# Moonlight Quest

[English](./README.md) | 简体中文

基于 [Moonlight Android](https://github.com/moonlight-stream/moonlight-android) 的 Quest 定制分支，版本基线为 Moonlight 12.2.1。保留上游串流实现，并针对 Meta Quest 头显补充输入与生命周期支持。

> 本项目是非官方分支，与 Moonlight Stream 或 Meta 无隶属或背书关系。与上游一样以 GPLv3 协议开源。

版本变化见 [更新日志](./CHANGELOG.md)。

## Quest 增强

- **Quest Touch 指针输入**：悬停即可移动主机光标，无需按键；扳机、A、X 映射为左键点击与拖拽；B、Y 映射为右键；握把映射为中键；左摇杆以高精度滚轮事件滚动。悬停与点击使用同一套屏幕绝对坐标原点。
- **摘下头显自动重连**：摘下头显不再结束串流界面。界面在短暂停止中被保留，回到前台后重建，并自动重连原主机与应用。主动退出与连接失败不会循环重试。
- **诊断日志**：debug 构建在 `MQInput` 下输出输入事件，在 `MQReconnect` 下输出重连生命周期事件。

## 构建

```bash
./gradlew :app:assembleNonRootDebug
./gradlew :app:assembleNonRootRelease
```

- Debug 包名：`com.limelight.debug`
- Release 包名：`com.limelight.unofficial`
- Release 产物默认未签名，发布前请使用自己的 keystore 签名。

## 设计文档

- [Quest 输入映射迭代](docs/new-paradigm/iterations/ITR-20261205-002-MoonlightQuest输入映射.md)
- [Quest 输入映射契约](docs/new-paradigm/contracts/app/src/main/java/com/limelight/binding/input/QuestTouchInputHandler.java.md)
- [摘下头显自动重连迭代](docs/new-paradigm/iterations/ITR-20261205-003-串流回前台自动重连.md)
- [串流界面契约](docs/new-paradigm/contracts/app/src/main/java/com/limelight/Game.java.md)
- [长按右键与键盘状态同步迭代](docs/new-paradigm/iterations/ITR-20261212-001-长按右键与键盘状态同步.md)

---

# Moonlight Android（上游）

[![AppVeyor Build Status](https://ci.appveyor.com/api/projects/status/232a8tadrrn8jv0k/branch/master?svg=true)](https://ci.appveyor.com/project/cgutman/moonlight-android/branch/master)
[![Translation Status](https://hosted.weblate.org/widgets/moonlight/-/moonlight-android/svg-badge.svg)](https://hosted.weblate.org/projects/moonlight/moonlight-android/)

[Moonlight for Android](https://moonlight-stream.org) 是 NVIDIA GameStream 与 [Sunshine](https://github.com/LizardByte/Sunshine) 的开源客户端。

Moonlight for Android 可以把 Windows PC 上的游戏串流到 Android 设备，支持局域网与互联网环境。

Moonlight 还提供 [PC 客户端](https://github.com/moonlight-stream/moonlight-qt) 与 [iOS/tvOS 客户端](https://github.com/moonlight-stream/moonlight-ios)。

开发进展见 [Discord](https://moonlight-stream.org/discord)，翻译工作可在 [Weblate](https://hosted.weblate.org/projects/moonlight/moonlight-android/) 参与。

## 下载

* [Google Play Store](https://play.google.com/store/apps/details?id=com.limelight)
* [Amazon App Store](https://www.amazon.com/gp/product/B00JK4MFN2)
* [F-Droid](https://f-droid.org/packages/com.limelight)
* [APK](https://github.com/moonlight-stream/moonlight-android/releases)

## 构建上游

* 安装 Android Studio 与 Android NDK
* 在 moonlight-android/ 目录执行 `git submodule update --init --recursive`
* 在 moonlight-android/ 下创建 `local.properties`，添加 `ndk.dir=` 属性并指向你的 NDK 目录
* 使用 Android Studio 或 gradle 构建 APK

## 作者

* [Cameron Gutman](https://github.com/cgutman)
* [Diego Waxemberg](https://github.com/dwaxemberg)
* [Aaron Neyer](https://github.com/Aaronneyer)
* [Andrew Hennessy](https://github.com/yetanothername)

Moonlight 由 [Case Western](http://case.edu) 的学生开发，起源于 [MHacks](http://mhacks.org) 项目。
