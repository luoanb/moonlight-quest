# Moonlight Quest

English | [简体中文](./README.zh-CN.md)

A Quest-focused fork of [Moonlight Android](https://github.com/moonlight-stream/moonlight-android), based on Moonlight 12.2.1. It keeps the upstream streaming stack and adds input and lifecycle support for Meta Quest headsets.

> This is an unofficial fork and is not affiliated with or endorsed by Moonlight Stream or Meta. It is distributed under the same GPLv3 license as upstream.

See the [changelog](./CHANGELOG.md) for version history.

## Quest enhancements

- **Quest Touch pointer input**: hovering moves the host cursor without pressing; trigger, A, and X map to left click and drag; B and Y map to right click; grip maps to middle click; the left stick scrolls with high-resolution wheel events. Hover and click share the same screen-absolute coordinate origin.
- **Headset reconnect**: removing the headset no longer finishes the stream activity. The activity is kept across the transient stop, recreated on return, and reconnects to the same host and app automatically. Explicit exits and connection failures are not retried in a loop.
- **Diagnostics**: debug builds log input events under `MQInput` and reconnect lifecycle events under `MQReconnect`.

## Build

```bash
./gradlew :app:assembleNonRootDebug
./gradlew :app:assembleNonRootRelease
```

- Debug package: `com.limelight.debug`
- Release package: `com.limelight.unofficial`
- Release output is unsigned by default; sign it with your own keystore before distribution.

## Design documents

- [Quest input mapping iteration](docs/new-paradigm/iterations/ITR-20261205-002-MoonlightQuest输入映射.md)
- [Quest input mapping contract](docs/new-paradigm/contracts/app/src/main/java/com/limelight/binding/input/QuestTouchInputHandler.java.md)
- [Headset reconnect iteration](docs/new-paradigm/iterations/ITR-20261205-003-串流回前台自动重连.md)
- [Long-press right click iteration](docs/new-paradigm/iterations/ITR-20261212-001-长按右键与键盘状态同步.md)
- [Stream activity contract](docs/new-paradigm/contracts/app/src/main/java/com/limelight/Game.java.md)

---

# Moonlight Android

[![AppVeyor Build Status](https://ci.appveyor.com/api/projects/status/232a8tadrrn8jv0k/branch/master?svg=true)](https://ci.appveyor.com/project/cgutman/moonlight-android/branch/master)
[![Translation Status](https://hosted.weblate.org/widgets/moonlight/-/moonlight-android/svg-badge.svg)](https://hosted.weblate.org/projects/moonlight/moonlight-android/)

[Moonlight for Android](https://moonlight-stream.org) is an open source client for NVIDIA GameStream and [Sunshine](https://github.com/LizardByte/Sunshine).

Moonlight for Android will allow you to stream your full collection of games from your Windows PC to your Android device,
whether in your own home or over the internet.

Moonlight also has a [PC client](https://github.com/moonlight-stream/moonlight-qt) and [iOS/tvOS client](https://github.com/moonlight-stream/moonlight-ios).

You can follow development on our [Discord server](https://moonlight-stream.org/discord) and help translate Moonlight into your language on [Weblate](https://hosted.weblate.org/projects/moonlight/moonlight-android/).

## Downloads
* [Google Play Store](https://play.google.com/store/apps/details?id=com.limelight)
* [Amazon App Store](https://www.amazon.com/gp/product/B00JK4MFN2)
* [F-Droid](https://f-droid.org/packages/com.limelight)
* [APK](https://github.com/moonlight-stream/moonlight-android/releases)

## Building
* Install Android Studio and the Android NDK
* Run ‘git submodule update --init --recursive’ from within moonlight-android/
* In moonlight-android/, create a file called ‘local.properties’. Add an ‘ndk.dir=’ property to the local.properties file and set it equal to your NDK directory.
* Build the APK using Android Studio or gradle

## Authors

* [Cameron Gutman](https://github.com/cgutman)  
* [Diego Waxemberg](https://github.com/dwaxemberg)  
* [Aaron Neyer](https://github.com/Aaronneyer)  
* [Andrew Hennessy](https://github.com/yetanothername)

Moonlight is the work of students at [Case Western](http://case.edu) and was
started as a project at [MHacks](http://mhacks.org).
