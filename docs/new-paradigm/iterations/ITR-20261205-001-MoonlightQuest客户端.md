# ITR-20261205-001 Moonlight Quest 客户端

> 文档状态：待确认
> 迭代状态：代码交付
> 上位依据：《产品迭代规则》及[愿景](../product/愿景.md)
> 适用范围：Moonlight Quest 客户端（独立产品）的首次产品变化：Quest 手柄鼠标兼容，后续再扩展协议/传输能力
> 下位产物：产品设计调整、文件级代码契约、实现、测试与验收结果
> 原始输入：[`BIN-20261205-001-MoonlightQuest客户端.md`](../inputs/BIN-20261205-001-MoonlightQuest客户端.md) · 输入 001–023

## 一、头脑风暴

### 需求理解

1. 以 Moonlight Android 12.2 源码为基础，维护一个独立的开源 Quest 串流客户端，使用自有名称、图标与应用 ID。
2. 首期解决 Quest 手柄在串流中无法按预期控制鼠标与桌面的问题。
3. 后续按需扩展协议、传输与新功能，且不破坏与 Sunshine 的兼容性。
4. 建立可重复的本地构建与 Quest 真机验证方法，支撑长期开发。

### 问题与现状

- 上游已有“手柄模拟鼠标”能力：长按 Start 750ms 切换鼠标模式，摇杆移动，按键映射左右键与滚轮（[ControllerHandler.java](../../../app/src/main/java/com/limelight/binding/input/ControllerHandler.java#L61)、[切换入口](../../../app/src/main/java/com/limelight/binding/input/ControllerHandler.java#L2370)）。
- 该能力假设手柄存在 Start 键且按键事件能直达应用；Quest Touch 手柄的按键布局与标准 Android 手柄不同，菜单键还可能被系统截获。
- Quest 手柄以何种 InputDevice 呈现、按键键码为何、应用能否接收，尚无本机一手证据；当前未连接 Quest，未做真机验证。
- 工作区已具备上游源码与可构建环境：JDK 17、SDK 37、NDK 29，`assembleNonRootDebug` 构建成功并产出 APK。

### 事实、推断与假设

- `[事实]` 上游鼠标事件路径支持 `SOURCE_MOUSE` 与 `SOURCE_MOUSE_RELATIVE`，并区分相对/绝对鼠标模式（[Game.java](../../../app/src/main/java/com/limelight/Game.java#L1806)）。
- `[事实]` 鼠标模拟模式的输入映射与按键/滚轮发送位于 ControllerHandler（[映射处理](../../../app/src/main/java/com/limelight/binding/input/ControllerHandler.java#L1262)）。
- `[事实]` 当前仓库为上游 12.2，子模块 moonlight-common-c 已初始化，非 root 调试包可构建。
- `[事实]` 2026-12-05 本机实测（28,001 条事件 + 08:31–08:43 逐键采集）确认官方 2D 输入映射：指针 hover、扳机与 A/X 的点击/拖拽、摇杆 SCROLL、B/Y→BACK、握把第二触点；A/X 与 B/Y 实际向下发，但被 vrshell 改写成注入触摸/虚拟 BACK，应用层无法区分同组按键。证据：[输入链路验证证据](ITR-20261205-001-输入链路验证证据.md)。
- `[事实]` 菜单/开始键在普通 2D 模式下不可达：官方 2D 输入映射未包含 Menu/Start；左手 ☰ 与右手 Oculus 键由系统消费；实测 `KEYCODE_MENU` 0 条、`KEYCODE_BACK` 8 条均来自 B/Y。上游“长按 Start 750ms 切鼠标模式”入口因此不可用，需改用确实下发的输入或 Gamepad Mode/外接手柄。
- `[假设]` 在应用内新增可配置的鼠标模式触发键与灵敏度，可在不改协议的前提下解决首期问题；验证方式为真机安装后逐键测试（补充调查 A 已否证：面键与摇杆不下发到应用）。
- `[假设]` 独立分发需要更换应用 ID、名称与图标以避开 Moonlight 商标；验证方式为安装包信息与侧载显示。

### 补充调查：输入链路与桌面控制规范（2026-12-05）

按 BIN 输入 016–017，先验证两条链路，再讨论“手柄交互→桌面行为”映射。仅记录已验证结论与仍存疑点。

#### A. Quest 手柄输入：系统 → 2D 应用可观测事件

| 项 | 已验证结论 | 证据 |
|---|---|---|
| 设备呈现 | 左右 Touch 手柄是 VR Runtime 创建的虚拟输入设备，类为 `KEYBOARD｜GAMEPAD｜JOYSTICK｜VR_PERIPHERAL`，keylayout 为 `oculus-device.kl` | `adb shell dumpsys input`（2026-12-05） |
| 声明能力 | 声明面键 BTN_EAST/NORTH/WEST、TL/TR/TL2/TR2、THUMBL/R、DPAD 与 ABS_X/Y/RX/RY/Z/RZ；摇杆量程 0..65533 | `adb shell getevent -pl` |
| 实际 evdev 事件 | 两次采集仅出现 BTN_TL、BTN_TR、BTN_TR2、BTN_START；无面键、无摇杆轴 | `/tmp/getevent.log`、`/tmp/getevent9.log` |
| 应用可枚举设备 | 应用收到设备变更，sources=0x65432112（含 JOYSTICK/GAMEPAD），轴范围完整 | `MQInput dev event=changed`（06:35:39） |
| 应用收到的事件 | 手柄设备自身的 KeyEvent/MotionEvent 为 0；应用可见的是 vrshell 合成的指针/触摸/滚动事件（见下方“验证结果”） | `/tmp/mqinput5.log`、`/tmp/mq_all.log` |
| 社区交叉验证 | 同款设备上 A/B/X/Y 与摇杆不产生任何 evdev 事件，仅扳机/握把可见 | [Meta 社区 2026-09 提问](https://communityforums.atmeta.com/questions-and-discussions-26/why-can-t-my-2d-app-apk-access-my-quest-2-s-controller-buttons-and-joystick-180313) |

官方输入映射（Meta 官方 2D 移植资料 [input-adaptation.md](https://github.com/meta-quest/agentic-tools/blob/main/skills/hz-android-2d-porting/references/input-adaptation.md)）：2D 面板没有触摸屏，系统把手柄指针、手势、蓝牙键鼠/手柄翻译为标准 Android `MotionEvent`/`KeyEvent`。

| 手柄动作 | 应用层收到 |
|---|---|
| 指向面板 | `ACTION_HOVER_ENTER`、`ACTION_HOVER_MOVE` |
| 扳机按下/抬起 | `ACTION_DOWN` / `ACTION_UP` |
| 扳机按住并移动 | `ACTION_MOVE`（拖拽） |
| 左摇杆上/下 | 垂直滚动（`AXIS_VSCROLL`） |
| 左摇杆左/右 | 水平滚动（`AXIS_HSCROLL`） |
| 握把 | 次级动作（上下文长按；官方提示不可靠） |
| B/返回 | `KEYCODE_BACK` |
| 蓝牙键盘/鼠标 | 标准 `KeyEvent`/`MotionEvent` |
| 蓝牙游戏手柄 | 标准 `SOURCE_JOYSTICK` 与 `AXIS_X/Y` 等 |

未出现在映射中：A/X/Y、菜单键、摇杆原始轴值、多指手势（仅单指针）。

**Gamepad Mode（Horizon OS 2.7+）**：系统可把 Touch Plus 模拟为 Xbox 手柄，[官方兼容 Xbox 与 Steam Link 的 2D 模式](https://www.uploadvr.com/qhorizon-os-2-7-adds-gamepad-emulation-and-207-hz-display-mode-240-hz-in-dev-mode/)；本机系统分支 `releases-oculus-14.0-v210`（≥2.7）。开启后 2D 应用应收到标准游戏手柄事件，待真机验证 Moonlight。

结论：应用层可收到的完整输入面 = 指针 hover/点击/拖拽、摇杆转滚动、握把次级动作、BACK、系统键盘、蓝牙键鼠/手柄标准事件；摇杆原始轴值收不到；A/X/B/Y 以注入点击/虚拟 BACK 形式可达，但同组内不可区分。这是平台输入模型，不是权限问题。

已补证：指针 source/toolType 与官方映射（见下方“验证结果”）；待补证：Gamepad Mode 下 `SOURCE_JOYSTICK`、握把多次采样、菜单键与 B 的区分。

#### B. Sunshine/Moonlight 桌面控制报文

| 能力 | 报文与单位 | 主机行为 | 证据 |
|---|---|---|---|
| 相对鼠标 | magic 0x07（Gen5），int16 deltaX/deltaY；可靠包，客户端合并累积 | Sunshine 直接转发平台相对移动，不做坐标变换 | [InputStream.c](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/InputStream.c#L707-L771)、[Input.h](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/Input.h#L39-L45) |
| 绝对鼠标 | magic 0x05，int16 x、y、width、height（客户端视频视图参考平面） | 归一化后映射到主机桌面分辨率边界 | [InputStream.c](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/InputStream.c#L774-L838)、[Limelight.h](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/Limelight.h#L572-L591) |
| 鼠标按键 | Gen5 按下 0x08 / 抬起 0x09；1 左、2 中、3 右、4 侧、5 扩展 | 平台按下/抬起注入 | [Input.h](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/Input.h#L62-L67)、[MouseButtonPacket.java](../../../app/src/main/java/com/limelight/nvstream/input/MouseButtonPacket.java) |
| 垂直滚轮 | magic 0x0A，int16；120=1 格（`LI_WHEEL_DELTA`） | 按 120 归一化后滚动 | [InputStream.c](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/InputStream.c#L1183-L1280)、[Input.h](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/Input.h#L111-L118) |
| 水平滚轮 | magic 0x55000001（Sunshine 扩展） | 仅 Sunshine；GFE 返回不支持 | [InputStream.c](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/InputStream.c#L1283-L1323) |
| 触控/笔 | magic 0x55000002/0x55000003，坐标归一化 0..1 | Sunshine 扩展，需主机 feature flag | [Input.h](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/Input.h#L126-L155)、[Limelight.h](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/Limelight.h#L615-L682) |
| 键盘 | VK 码 + modifier，Gen5 | 平台键盘注入 | [Limelight.h](../../../app/src/main/jni/moonlight-core/moonlight-common-c/src/Limelight.h#L694-L700) |
| 本机主机 | Sunshine 2026.914 创建两个 uinput 鼠标：相对（REL_X/Y/WHEEL/HWHEEL）与绝对（ABS_X/Y） | 相对/绝对为两条独立注入路径 | `/proc/bus/input/devices`、`/sys/class/input/event258-259` |

限制：绝对鼠标在部分游戏不生效；相对鼠标受主机指针加速影响；`LiSendMouseMoveAsMousePositionEvent` 可用绝对包承载相对增量规避加速（本仓库 `absoluteMouseMode` 分支）。原生触控发送在当前客户端被注释禁用（[Game.java](../../../app/src/main/java/com/limelight/Game.java#L2067)），触摸实际走绝对鼠标。

#### 验证方案（2026-12-05）

目标：以官方映射为预期值，本机逐项实测 A；验证 Gamepad Mode 下 Moonlight 是否收到标准手柄事件。这是产出 C“手柄交互→桌面行为”映射表之前必须完成的实测。

1. 埋点补齐（唯一代码改动）：InputLogger 的 motion 行增加 `source、deviceId、pointerCount、buttonState、flags、toolType、AXIS_VSCROLL/HSCROLL`；debug-only，不改输入行为。
2. 三路采集：`adb logcat -s MQInput`；`adb shell getevent -lt`；前后各一次 `dumpsys window`/`dumpsys input`；主机侧 `xdotool getmouselocation` 验证下发是否驱动桌面。
3. 操作脚本 A（普通模式，约 60 秒）：指针画圈 → 扳机点按 → 扳机按住拖动 → 左摇杆上/下 → 左摇杆左/右 → 握把 → B → A/X/Y。
4. 操作脚本 B（Gamepad Mode，约 60 秒）：设置开启 → Meta+Menu 切换 → A/B/X/Y → 双摇杆推满 → 扳机。
5. 判定矩阵：逐项记录官方预期、实收事件、字段与结论；无事件也记录。
6. 产出：把 A 表更新为“官方预期 vs 本机实测”，据此决定 C 输入模型（指针/滚动 vs Gamepad Mode/外接手柄）。

门禁：埋点属代码变更，需经产品设计、契约、交付阶段；采集属只读诊断。

#### 验证结果

2026-12-05 本机实测已完成。完整事实、统计表、结论与原始日志见独立证据文档：[`ITR-20261205-001-输入链路验证证据.md`](ITR-20261205-001-输入链路验证证据.md)。

一句话结论：官方映射逐项成立；A/X 走注入触摸点击、B/Y 走虚拟 BACK，应用层无法区分同组按键；握把仅 1 次样本，菜单与 B/Y 未区分。

### 候选方案

| 方案 | 产品上怎么做 | 对应需求理解 | 最强反对 |
|---|---|---|---|
| P1 输入映射增强 | 在现有 ControllerHandler 内为 Quest 手柄增加可配置鼠标模式入口（触发键组合、灵敏度、滚轮），不触碰串流协议 | 1、2、4 | 若 Quest 系统截获目标按键或手柄以非标准设备呈现，纯应用层映射仍可能无法触发 |
| P2 虚拟鼠标注入 | 把手柄事件转换为 Android 虚拟鼠标事件，复用现有鼠标路径 | 1、2 | 需要额外权限或系统能力，Quest 限制未知，可能与独立分发冲突 |
| P3 重写输入层 | 引入统一输入抽象，重构手柄/鼠标/键盘处理后再做 Quest 适配 | 1、2、3、4 | 范围过大，首期无法交付，风险与验证成本最高 |

补充调查 A 后：未开启 Gamepad Mode 且未接外接手柄时，应用层只有指针/滚动/次级动作，P1/P2 依赖的面键与轴前提不成立；P1 仅在 Gamepad Mode 或外接蓝牙手柄下成立。方案需在 C 映射确认后重新选型。

### 未知与验证路径

- 已解决：官方输入映射（见补充调查 A）；面键与原始轴不下发，摇杆转滚动，扳机转点击/拖拽。
- 已解决：菜单/开始键不可达（官方 2D 映射不含、本机 0 事件），上游“长按 Start”入口不可用。
- 已解决：Sunshine/Moonlight 鼠标、按键与滚轮报文语义（见补充调查 B）。
- 已解决：应用内指针事件的 source/toolType/flags（见“验证结果”，2026-12-05）。
- 待验证：开启 Gamepad Mode 后，Moonlight 是否收到标准 `SOURCE_JOYSTICK` 事件。
- 待决策（A/B 确认后）：C“手柄交互→桌面行为”映射表，逐项标注可达/不可达。
- 独立分发的名称、图标与 GPLv3 合规：另行确认；不阻断首期编码。

### 推荐

尚未形成推荐：A 已本机实测、B 已源码与主机验证；待用户确认后产出 C 映射表并选择方案，C 确认前不进入产品设计。

### 非目标

- 不开发主机端串流服务，不修改 Sunshine。
- 首期不扩展串流协议，不做完整 VR 空间多屏。
- 首期不完成商店上架与品牌资产定稿，仅保证可侧载安装。

### 阶段决定

- 结论：先增加手柄输入日志采集，用一手事件证据分析问题；P1/P2/P3 暂缓选择
- 确认日期：2026-12-05（BIN 输入 009）

## 二、产品设计

### 目标

在不改变串流行为的前提下，采集 Quest 手柄的原始输入事件，形成可复现的一手证据，用于定位鼠标控制不兼容的原因并支撑后续方案选择。

### 范围

- 采集点覆盖三层：应用输入入口、手柄处理器决策、鼠标下发到主机。
- 覆盖设备元数据、按键、轴/摇杆、触摸板、运动传感器、派生状态与下发动作。
- 输出到 logcat，统一 tag、单行格式，可用 adb 过滤。
- 仅调试构建输出；release 构建默认关闭。

主机桌面是否响应由真机画面与日志时间点对照确认，不在应用内采集。

### 非目标

- 不做日志界面、文件导出、自动分析或上报。
- 不记录键盘文本、画面、网络内容与个人信息。
- 不修改输入映射与串流协议。

### 使用者行为

1. 开发者安装 debug 包并连接 Quest 手柄。
2. 逐个按下按键、移动摇杆/扳机/握把。
3. 执行 `adb logcat -s MQInput`，看到设备、按键、轴与状态变化，并区分应用内处理器是否消费事件。

### 约束

- 只使用现有 Android 输入路径，不引入新依赖。
- 字段稳定、单行输出，不得影响正常输入分发。
- 设备标识与 descriptor 仅用于本地诊断，不落盘、不上报。

### 可验收条件

1. 手柄连接/断开时，输出 deviceId、name、sources、keyLayout 与轴范围。
2. 任意按键按下/抬起，输出 keyCode 及名称、action、scanCode、metaState、eventTime。
3. 摇杆、扳机、握把变化时，输出轴名、数值与时间。
4. 设备声明的触摸板与传感器事件可输出。
5. `adb logcat -s MQInput` 可完整过滤；release 构建无此输出。
6. 日志能区分应用内各输入处理器是否消费事件。
7. 应用输入入口的按键、指针与运动事件可输出，含 flags、source 与是否被消费。
8. 鼠标移动、按键、滚轮与位置下发到主机时可输出对应动作。

### 产品设计影响

- [愿景.md](../product/愿景.md)：无影响——诊断能力不改变目标用户、成功状态与长期边界。
- 术语表.md：不适用——尚未建立；本次不引入需要长期稳定的业务术语。
- 产品边界.md、产品形态.md、能力构成.md：不适用——尚未建立；本次为调试能力，不改变产品定位、形态与能力边界。
- flows/：不适用——尚未建立。

### 待决策项

- 无。日志开关已定为 debug 开启、release 关闭；device descriptor 仅写入本地 logcat，不落盘、不上报。

### 阶段确认结论与日期

- 结论：已确认产品设计
- 日期：2026-12-05（BIN 输入 011）

## 三、代码契约

| 受影响目标代码文件 | 文件级契约 | 动作 | 影响摘要 | 状态 |
|---|---|---|---|---|
| `app/src/main/java/com/limelight/binding/input/InputLogger.java` | [`InputLogger.java.md`](../contracts/app/src/main/java/com/limelight/binding/input/InputLogger.java.md) | 更新 | motion 入口补齐 `source/pointerCount/buttonState/flags/toolType` 与滚动轴，设备为空也输出 | 生效 |
| `app/src/main/java/com/limelight/binding/input/ControllerHandler.java` | [`ControllerHandler.java.md`](../contracts/app/src/main/java/com/limelight/binding/input/ControllerHandler.java.md) | 更新 | 在设备生命周期、按键、轴、触摸板与鼠标模式切换处调用日志 | 生效 |
| `app/src/main/java/com/limelight/Game.java` | [`Game.java.md`](../contracts/app/src/main/java/com/limelight/Game.java.md) | 更新 | 新增 `dispatchKeyEvent`、`dispatchGenericMotionEvent`、`dispatchTouchEvent` 三个分发级日志；`onCapturedPointer` 沿用现有入口，构成完整 UI 输入入口 | 生效 |

### 待决策项

- 无——`InputLogger` 与 `Game` 契约已确认（BIN 输入 024）。
- 产品设计影响：无——沿用 §二 已确认的日志采集范围，本次仅扩展诊断字段；用户要求先出契约（BIN 输入 023）。

### 阶段确认结论与日期

- 结论：范围扩展已确认
- 日期：2026-12-05（BIN 输入 015）
- 本次：`InputLogger` motion 字段扩展与 `Game` 分发级入口契约已确认（2026-12-05，BIN 输入 024）

## 四、代码交付

### 已批准实施计划

- 批准依据：BIN 输入 014，用户直接下达执行指令
- 变更范围：新增 `InputLogger.java`；在 `ControllerHandler.java` 的设备生命周期、按键、运动、触摸板与鼠标模拟状态处接入日志；按 BIN 输入 015 扩展到 `Game.java` 输入入口与鼠标下发点。不改串流协议。
- 实施顺序：新增日志类 → 接入 ControllerHandler → 构建复检 → 真机日志验证
- 验证方式：`./gradlew :app:assembleNonRootDebug`；`adb logcat -s MQInput`
- 停止点：构建通过并完成契约一致性审查后进入人工验收；无真机时明确标注未验证

### 交付记录

- 执行时间：2026-12-05
- 变更范围：新增 `InputLogger.java`；`ControllerHandler.java` 在设备增删改、按键、运动、触摸板与鼠标模拟状态处接入日志；按 BIN 输入 015 扩展后，`Game.java` 在输入入口与鼠标下发处接入日志。未修改串流协议或既有输入语义。
- 契约映射：与“代码契约”章节一致，三份契约状态均为生效。
- 项目原生检查：
  - `./gradlew :app:assembleNonRootDebug`：通过，APK 产出 `app/build/outputs/apk/nonRoot/debug/app-nonRoot-debug.apk`。
  - `./gradlew :app:lintNonRootDebug`：通过，报告 `app/build/reports/lint-results-nonRootDebug.html`。
- 指标检测：不适用——现有指标适配器仅覆盖 JavaScript，无 Java/Android 适配器。
- 契约一致性：
  - `InputLogger`：仅 `BuildConfig.DEBUG` 输出；tag 为 `MQInput`；设备、按键、全量轴值与精度、触摸板、鼠标模拟、入口事件与下发动作字段齐全；异常不外抛；不记录键盘文本。
  - `ControllerHandler`：四个输入入口返回值不变并记录 `handled`；设备增删改、鼠标模拟切换与模拟鼠标下发均调用日志。
  - `Game`：按键、运动、触摸入口均记录事件与消费结果；鼠标移动、按键、滚轮与位置在下发点记录；返回值与分发顺序不变。
- 真机验证（2026-12-05）：
  - 安装 `com.limelight.debug` 到 Quest 3；`Game` 为当前焦点窗口，输入通道响应正常。
  - 90 秒采集 `adb logcat -s MQInput`：仅 8 条 `entry key ... code=4(KEYCODE_BACK) src=0x2002`，无任何手柄按键、轴或触摸进入应用。
  - 同期 `adb shell getevent -lt` 记录到 `BTN_TL`、`BTN_TR` 的 DOWN/UP，证明手柄产生原始事件。
  - 结论：当前 Quest 系统层未把控制器按键/轴事件下发到应用，应用层日志无法采集这段原始输入；需继续确认真实下发路径。
- 修复与复检：初次构建通过；补充轴精度与全量轴值输出后，重新执行构建与 lint，均通过；入口与下发日志实现后再次构建通过。
- 剩余风险：Quest 系统拦截导致应用层只能看到虚拟 BACK；下发日志尚无真实输入触发验证。
- 交付摘要：端到端日志能力已实现，构建与 lint 通过；真机证明控制器原始事件在系统层被拦截，应用内日志目前只能覆盖应用实际收到的事件。
- 2026-12-05 增量交付（BIN 输入 024）：
  - `InputLogger`：新增 `logDispatch`；按键与 motion 行补齐全部字段，缺失值输出 `-`；`getDevice()` 为空仍输出；motion 取消轴值去重，每个事件都记录。
  - `Game`：新增 `dispatchKeyEvent`、`dispatchGenericMotionEvent`、`dispatchTouchEvent`，在 View 分发前记录，返回值与分发顺序不变；`onCapturedPointer` 沿用现有入口。
  - 测试：`InputLoggerTest` 10/10 通过，新增 dispatch 行、无设备 motion、滚动轴三个用例。
  - 构建：`assembleNonRootDebug` 通过；`lintNonRootDebug` 通过；APK 已安装到 `2G97C5ZJ3D01WJ`。
  - 契约一致性：`InputLogger`、`Game` 两份契约均为生效状态，字段与入口和实现一致；未修改串流协议。
  - 待验证：真机 60 秒三路采集尚未执行，验证方案见 §一“验证方案”。

## 五、状态历史

| 日期 | 原状态 | 新状态 | 人的确认或原因 |
|---|---|---|---|
| 2026-12-05 | — | 头脑风暴 | 创建迭代；等待愿景独立确认 |
| 2026-12-05 | 头脑风暴（愿景阻塞） | 头脑风暴 | 用户确认愿景（BIN 输入 008），开始头脑风暴 |
| 2026-12-05 | 头脑风暴 | 产品设计 | 用户确认按日志清单进入产品设计（BIN 输入 010） |
| 2026-12-05 | 产品设计 | 代码契约 | 产品设计确认（BIN 输入 011）；用户要求进入代码契约（BIN 输入 012） |
| 2026-12-05 | 代码契约 | 代码交付 | 契约确认（BIN 输入 013）；用户直接下达执行指令（BIN 输入 014） |
| 2026-12-05 | 代码交付 | 代码契约 | 真机日志为 0；用户要求补齐“原始输入→桌面响应”全流程日志（BIN 输入 015），重开契约阶段 |
| 2026-12-05 | 代码契约 | 代码交付 | 入口与下发日志实现完成，构建通过；范围扩展获用户指令确认（BIN 输入 015） |
| 2026-12-05 | 代码交付 | 头脑风暴 | 用户要求先整理并验证输入链路与桌面控制两项规范，再讨论映射（BIN 输入 016–017），重新评估方案方向 |
| 2026-12-05 | 头脑风暴 | 代码契约 | 用户要求先出契约（BIN 输入 023）；产品设计沿用已确认的日志采集范围，仅扩展 motion 诊断字段 |
| 2026-12-05 | 代码契约 | 代码交付 | 用户确认执行（BIN 输入 024），开始实现全字段日志与四个 UI 输入入口 |
