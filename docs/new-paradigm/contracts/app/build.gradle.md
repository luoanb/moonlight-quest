# Android 构建配置（`build.gradle`）代码契约

> 文档状态：生效
> 目标代码文件：`app/build.gradle`
> 所属产品能力：客户端构建
> 上位依据：《代码契约规则》与 [ITR-20261213-001](../../iterations/ITR-20261213-001-GitHub工作流构建方案.md) 产品设计
> 适用范围：变体、版本号、签名与产物形状；不覆盖工作流触发与发布
> 下位产物：对应构建脚本实现、APK/AAB 与构建证据
> 变更依据：[`BIN-20261213-001-GitHub工作流构建方案.md`](../../inputs/BIN-20261213-001-GitHub工作流构建方案.md) · 输入 001–008

## 文件定位

- 文件角色：Android 应用模块的 Gradle 构建脚本。
- 所属组件：Android 客户端构建。
- 核心对象：product flavor、build type、版本号、签名配置、native 编译与打包配置。
- 协作对象：`ci.yml`、`release.yml`（调用任务并注入版本号与环境变量）；NDK 与 `moonlight-common-c` 子模块（被编译，不受本契约治理）。

## 作用

定义 `nonRoot` 与 `root` 两个变体及 release 构建类型：为工作流提供可注入的 `versionCode`/`versionName`，在提供签名环境变量时给 release 产物签名，并稳定产出 4 个 ABI 的 APK 与 AAB。

## 职责边界

负责：
- flavor 与 applicationId：`nonRoot`（release 加 `.unofficial`）、`root`（`.root`，`maxSdk 25`）。
- SDK 与工具链：minSdk 21、targetSdk 36、compileSdk 37、NDK 29、Java 17 源码级。
- 版本号：优先 `-PversionCode`/`-PversionName`，缺省 317 与 12.2.2。
- 签名：`MOONLIGHT_KEYSTORE_PATH`、`MOONLIGHT_KEYSTORE_PASSWORD`、`MOONLIGHT_KEY_ALIAS`、`MOONLIGHT_KEY_PASSWORD` 四项齐全时配置 release 签名，否则产出 unsigned。
- release 的 minify、proguard、bundle 拆分与 4 ABI native 打包。

不负责：
- 触发时机、审批、上传与 Release 创建；由工作流负责。
- keystore 的生成、存储与轮换；密钥只经环境变量进入。
- debug 变体的使用；debug 仍定义但 CI 不构建。
- Java 逻辑、NDK 源码与资源内容。

## 外部操作

- `assembleNonRootRelease -> app-nonRoot-release(.signed).apk`
- `bundleNonRootRelease -> app-nonRoot-release.aab`
- `assembleRootRelease -> app-root-release(.signed).apk`
- `testNonRootReleaseUnitTest -> test reports`
- `lintNonRootRelease -> lint reports`

输入条件：签名相关操作需四项环境变量齐全；版本号属性缺省时回退。

## 公共类型

- `flavor`：`nonRoot`、`root`。
- `versionCode`：整数属性，默认 317。
- `versionName`：字符串属性，默认 `12.2.2`。
- `signingEnv`：上述四个 `MOONLIGHT_*` 环境变量。

## 稳定错误

- `versionCode` 非整数：配置阶段失败，不产出任何变体。
- native 编译失败：对应 assemble/bundle 任务失败。
- 签名变量部分缺失：按未配置签名处理，产出 unsigned，不报错；由发布工作流的校验门禁拒绝发布。

## 整体保证

- 产物 `versionCode`/`versionName` 等于注入值或缺省值。
- 每个 APK/AAB 含 `arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64` 四个 `libmoonlight-core.so`；root 变体额外含 `evdev_reader`。
- 无签名变量时产物不含签名块，`apksigner verify` 失败。
- 密钥只从环境变量读取，不写入仓库、日志或构建缓存键。
- debug 变体不读取任何签名环境变量。

## 跨文件依赖

无。工作流对本文件的依赖在其各自契约中声明。
