# ITR-20261205-001 Moonlight Quest 客户端

> 迁移说明：本文已停止追加（篇幅超出 5000 字约束）；交互映射另见 [ITR-20261205-002](ITR-20261205-002-MoonlightQuest输入映射.md)，输入链路证据见 [证据附件](ITR-20261205-001-输入链路验证证据.md)。

> 文档状态：待确认
> 迭代状态：头脑风暴
> 上位依据：《产品迭代规则》及[愿景](../product/愿景.md)
> 适用范围：Moonlight Quest 客户端（独立产品）的首次产品变化：Quest 手柄鼠标兼容，后续再扩展协议/传输能力
> 下位产物：产品设计调整、文件级代码契约、实现、测试与验收结果
> 原始输入：[`BIN-20261205-001-MoonlightQuest客户端.md`](../inputs/BIN-20261205-001-MoonlightQuest客户端.md) · 输入 001–035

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
| 本机主机 | 存在两个 `libvirtualhid` uinput 鼠标：相对（REL_X/Y/WHEEL/HWHEEL）与绝对（ABS_X/Y） | 相对/绝对为两条独立注入路径；是否由当前 Sunshine 进程创建未验证 | `/proc/bus/input/devices`、`/sys/class/input/event258-259` |

限制：绝对鼠标在部分游戏不生效；相对鼠标受主机指针加速影响；`LiSendMouseMoveAsMousePositionEvent` 可用绝对包承载相对增量规避加速（本仓库 `absoluteMouseMode` 分支）。原生触控发送在当前客户端被注释禁用（[Game.java](../../../app/src/main/java/com/limelight/Game.java#L2067)），触摸实际走绝对鼠标。

验证边界（2026-12-05）：上表报文格式来自源码核对；主机侧只确认两个 `libvirtualhid` 注入设备存在，未抓包，也未验证报文实际驱动主机行为。不得表述为“B 已验证”，端到端验证见补充调查 C（BIN 输入 025）。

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

#### C. Sunshine 端到端报文验证方案（待确认）

目标：用脚本化输入报文直接驱动 Sunshine，逐项核对补充调查 B 的报文语义与主机行为，消除“源码核对被当成已验证”的偏差（BIN 输入 025–028）。

范围：相对鼠标、绝对鼠标、左/中/右/侧键、垂直滚轮（普通与高精度）、水平滚轮、键盘、触摸、笔。Gamepad 报文不纳入：与 B 表及首期鼠标问题无关。

载体：本机编译仓库子模块 `moonlight-common-c` 为最小客户端，使用假解码回调；完成 `/launch` 与 RTSP 握手后按序调用输入 API。控制流按 Gen5 规则 AES-GCM 加密，因此不手写原始 UDP 报文。不改产品代码与串流协议。

| # | 模拟交互 | 发送接口 / magic | 预期主机行为 |
|---|---|---|---|
| 1 | 相对移动 +100 / -100 | `LiSendMouseMoveEvent` / 0x07 | 光标右移后移回 |
| 2 | 绝对定位四角 | `LiSendMousePositionEvent` / 0x05 | 光标跳到对应位置 |
| 3 | 左/中/右键 | `LiSendMouseButtonEvent` / 0x08、0x09 | 对应 ButtonPress/Release |
| 4 | 侧键 X1/X2 | 同上 | 前进/后退事件 |
| 5 | 垂直滚轮 ±1、±120 | `LiSendScrollEvent`、`LiSendHighResScrollEvent` / 0x0A | Button4/5 |
| 6 | 水平滚轮 ±1 | `LiSendHighResHScrollEvent` / 0x55000001 | Button6/7 |
| 7 | 键盘 A、Shift+A | `LiSendKeyboardEvent` / 0x03、0x04 | 对应 KeyPress/Release |
| 8 | 触摸按下/移动/抬起 | `LiSendTouchEvent` / 0x55000002 | 触摸或指针事件 |
| 9 | 笔悬停/按下/移动 | `LiSendPenEvent` / 0x55000003 | 笔或指针事件 |

前置与回滚：将自签客户端证书加入 Sunshine 受信列表并重启用户服务；执行前备份 `sunshine_state.json`。该改动仅在方案批准后执行，结束恢复备份并删除 `/tmp/mq-lab-test`。当前主机已恢复原状态（4 个既有配对设备），无持久改动。

观测与判定：光标用 `xdotool getmouselocation`；按键、滚轮与键盘在 `xev` 测试窗口记录；触摸/笔以 X 事件或宿主实际反应为准，无法呈现时记为“未验证”，不得判通过。每步记录预期、实测、通过/失败；不符项作为反证回写 B 表。

风险：注入输入作用于当前焦点窗口。执行前聚焦 `xev`，不使用 Enter 与终端命令类按键；结束后调用 `/cancel` 退出会话。

已确认：载体为本机最小客户端；Gamepad 报文不纳入（2026-12-05，BIN 输入 030）。执行结果见 §四 增量 2 交付记录。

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
- 已核对、未端到端验证：Sunshine/Moonlight 鼠标、按键与滚轮报文语义（见补充调查 B）。
- 待验证：B 表报文能否实际驱动 Sunshine 产生预期主机行为（见补充调查 C）。
- 已解决：应用内指针事件的 source/toolType/flags（见“验证结果”，2026-12-05）。
- 待验证：开启 Gamepad Mode 后，Moonlight 是否收到标准 `SOURCE_JOYSTICK` 事件。
- 待决策（A/B 确认后）：C“手柄交互→桌面行为”映射表，逐项标注可达/不可达。
- 独立分发的名称、图标与 GPLv3 合规：另行确认；不阻断首期编码。

### 推荐

尚未形成推荐：A 已本机实测；B 仅完成源码核对与主机设备存在性确认，端到端未验证（验证方案见补充调查 C）；待该方案确认并执行后，再产出交互映射表并选择方案，之前不进入产品设计。

### 非目标

- 不开发主机端串流服务，不修改 Sunshine。
- 首期不扩展串流协议，不做完整 VR 空间多屏。
- 首期不完成商店上架与品牌资产定稿，仅保证可侧载安装。

### 阶段决定

- 结论：先增加手柄输入日志采集，用一手事件证据分析问题；P1/P2/P3 暂缓选择
- 确认日期：2026-12-05（BIN 输入 009）
- 本次方向选择：接受“本机最小客户端”作为 B 验证载体；Gamepad 报文不纳入
- 确认日期：2026-12-05（BIN 输入 029–030）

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

### 增量 2：Sunshine 端到端报文验证工具（待确认）

#### 目标

提供可复现的本机验证工具，用脚本化输入报文驱动 Sunshine，逐项核对补充调查 B 的报文语义与主机行为，产出可复核的通过/失败记录。

#### 范围

- 覆盖 9 类交互：相对鼠标、绝对鼠标、左/中/右/侧键、垂直滚轮（普通/高精度）、水平滚轮、键盘、触摸、笔；Gamepad 不纳入。
- 验证资产位于 `tests/input-probe/`：`main.c`（输入探针）、`sunshine_client.py`（控制面启动/取消）、`xi_observer.c`（XI2 raw 事件观测）、`state_poller.c`（全局按键/指针状态轮询）。
- 探针复用仓库子模块的传输与加密实现，不手写控制流报文；控制面与观测器只用系统标准库/X11。
- 通过本机自签客户端证书完成 `/launch` 与 RTSP 握手；证书只用于本地验证。
- 每步输出接口、magic、参数与时间戳；观测器输出设备、事件与时间戳；不写入产品数据。

#### 非目标

- 不修改 Moonlight 应用代码、Sunshine 源码或串流协议。
- 不验证 Gamepad、画质、网络质量与性能。
- 不做产品级 GUI 自动化；观测器只读记录，不注入宿主输入。

#### 使用者行为

1. 构建：按迭代记录的命令编译探针与两个观测器；控制面脚本只做语法检查。
2. 准备：备份 `sunshine_state.json`，加入测试证书，重启 Sunshine 用户服务。
3. 启动：`sunshine_client.py launch` 取得 `RIKEY`、`RIKEYID`、`SESSION`。
4. 运行：探针建立最小串流会话（假解码），按序发送 9 类交互；并行运行 `xi_observer` 与 `state_poller`。
5. 观测：移动看 `xdotool`/状态轮询，按键/滚轮/键盘看 raw 事件与状态轮询；无法观测记“未验证”。
6. 结束：`sunshine_client.py cancel`，退出会话并恢复状态备份。

#### 约束

- 仅作验证用途，不进入 APK、不参与发布。
- 不改变产品行为；失败只作为 B 表的反证，不改写产品结论。
- 证书与备份仅存本地临时目录，不提交仓库。

#### 可验收条件

1. 能在本机构建并启动，日志显示 `/launch`、RTSP、控制流三阶段。
2. 按固定顺序发送 9 类交互，每步输出接口、magic、参数与时间戳。
3. 相对/绝对移动、按键、滚轮、键盘可在宿主侧观测到对应结果。
4. 控制面脚本在 `/launch` 200 时输出 `RIKEY`、`RIKEYID`、`SESSION`；观测器输出设备清单与事件行。
5. 触摸/笔无法呈现时输出“未验证”，不得标记通过。
6. 任一交互异常时记录原因并以非零码退出；结束后会话退出，配对列表可恢复到执行前状态。

#### 产品设计影响

- 愿景、术语表、产品边界、产品形态、能力构成、flows：无影响——验证工具不改变产品定位、形态、能力与跨迭代语义。

#### 待决策项

- 无——载体与 Gamepad 范围已由 BIN 输入 030 确认；验证脚本资产化已由 BIN 输入 033 确认。

#### 阶段确认结论与日期

- 结论：已确认产品设计
- 日期：2026-12-05（BIN 输入 031）

## 三、代码契约

| 受影响目标代码文件 | 文件级契约 | 动作 | 影响摘要 | 状态 |
|---|---|---|---|---|
| `app/src/main/java/com/limelight/binding/input/InputLogger.java` | [`InputLogger.java.md`](../contracts/app/src/main/java/com/limelight/binding/input/InputLogger.java.md) | 更新 | motion 入口补齐 `source/pointerCount/buttonState/flags/toolType` 与滚动轴，设备为空也输出 | 生效 |
| `app/src/main/java/com/limelight/binding/input/ControllerHandler.java` | [`ControllerHandler.java.md`](../contracts/app/src/main/java/com/limelight/binding/input/ControllerHandler.java.md) | 更新 | 在设备生命周期、按键、轴、触摸板与鼠标模式切换处调用日志 | 生效 |
| `app/src/main/java/com/limelight/Game.java` | [`Game.java.md`](../contracts/app/src/main/java/com/limelight/Game.java.md) | 更新 | 新增 `dispatchKeyEvent`、`dispatchGenericMotionEvent`、`dispatchTouchEvent` 三个分发级日志；`onCapturedPointer` 沿用现有入口，构成完整 UI 输入入口 | 生效 |
| `tests/input-probe/main.c` | [`main.c.md`](../contracts/tests/input-probe/main.c.md) | 新增 | 本机脚本化输入报文验证工具；9 类交互；不修改产品代码与协议 | 生效 |
| `tests/input-probe/sunshine_client.py` | [`sunshine_client.py.md`](../contracts/tests/input-probe/sunshine_client.py.md) | 新增 | 控制面 `/applist`、`/launch`、`/cancel`，输出会话参数 | 生效 |
| `tests/input-probe/xi_observer.c` | [`xi_observer.c.md`](../contracts/tests/input-probe/xi_observer.c.md) | 新增 | XI2 raw 事件观测，焦点无关 | 生效 |
| `tests/input-probe/state_poller.c` | [`state_poller.c.md`](../contracts/tests/input-probe/state_poller.c.md) | 新增 | 全局按键/指针状态轮询，作为补充观测 | 生效 |

### 待决策项

- 无——`tests/input-probe/main.c` 契约已确认（BIN 输入 032），实施计划随执行指令批准。
- 产品设计影响：无——沿用 §二 已确认的验证工具范围；用户要求确认产品设计后直接出契约（BIN 输入 031）。
- `InputLogger` 与 `Game` 契约已于 BIN 输入 024 确认。

### 阶段确认结论与日期

- 结论：范围扩展已确认
- 日期：2026-12-05（BIN 输入 015）
- 本次：`InputLogger` motion 字段扩展与 `Game` 分发级入口契约已确认（2026-12-05，BIN 输入 024）
- 本次：`tests/input-probe/main.c` 契约已确认（2026-12-05，BIN 输入 032）
- 本次：`tests/input-probe/sunshine_client.py`、`xi_observer.c`、`state_poller.c` 契约已确认（2026-12-05，BIN 输入 033）
- 本次：B 剩余端到端项采用设备级 evdev 采集闭合，读取 `libvirtualhid` 的 Keyboard/Mouse/Mouse (Absolute) 设备（2026-12-05，BIN 输入 035）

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
  - 结论（已被后续采集修正）：该次采集未收到手柄事件；后续 08:11–08:15 完整采集证明事件存在，原结论不成立，见证据文档。
- 修复与复检：初次构建通过；补充轴精度与全量轴值输出后，重新执行构建与 lint，均通过；入口与下发日志实现后再次构建通过。
- 剩余风险：首期 90 秒采集条件不充分曾导致误判；完整结论以证据文档为准。
- 交付摘要：端到端日志能力已实现，构建与 lint 通过；完整真机采集见证据文档。
- 2026-12-05 增量交付（BIN 输入 024）：
  - `InputLogger`：新增 `logDispatch`；按键与 motion 行补齐全部字段，缺失值输出 `-`；`getDevice()` 为空仍输出；motion 取消轴值去重，每个事件都记录。
  - `Game`：新增 `dispatchKeyEvent`、`dispatchGenericMotionEvent`、`dispatchTouchEvent`，在 View 分发前记录，返回值与分发顺序不变；`onCapturedPointer` 沿用现有入口。
  - 测试：`InputLoggerTest` 10/10 通过，新增 dispatch 行、无设备 motion、滚动轴三个用例。
  - 构建：`assembleNonRootDebug` 通过；`lintNonRootDebug` 通过；APK 已安装到 `2G97C5ZJ3D01WJ`。
  - 契约一致性：`InputLogger`、`Game` 两份契约均为生效状态，字段与入口和实现一致；未修改串流协议。
  - 真机验证（2026-12-05）：已完成，28,001 条事件，结论与原始统计见[输入链路验证证据](ITR-20261205-001-输入链路验证证据.md)。本节“未收到手柄事件”的旧记录仅对应首次 90 秒采集，已被后续逐键采集修正（BIN 输入 025）。

### 增量 2：Sunshine 端到端报文验证工具

#### 已批准实施计划

- 批准依据：BIN 输入 032，用户确认单文件方案并直接下达执行指令。
- 变更范围：仅新增 `tests/input-probe/main.c`；不修改 Android 应用、`moonlight-common-c` 子模块、Sunshine 配置；不新增构建脚本。
- 构建命令：
```bash
SRC=app/src/main/jni/moonlight-core/moonlight-common-c
gcc -O2 -DNDEBUG -DHAS_SOCKLEN_T -DENET_BUILDING_LIB \
  -I$SRC/src -I$SRC/enet/include -I$SRC/nanors -I$SRC/nanors/deps -I$SRC/nanors/deps/obl \
  tests/input-probe/main.c $SRC/src/*.c $SRC/nanors/rs.c $SRC/nanors/deps/obl/*.c $SRC/enet/*.c \
  -lssl -lcrypto -lpthread -lm -o /tmp/mq-input-probe
```
- 验证：构建与 `--dry-run` 通过后，用本机 Sunshine 执行端到端验证；宿主侧用 `xdotool`、`xev` 与 XI2 raw 事件观测。
- 停止点：验证结果写入本节并提交人工验收。

#### 交付记录

- 执行时间：2026-12-05。
- 构建：探针通过，无编译错误；`xi_observer.c`、`state_poller.c` 编译并短跑通过；`sunshine_client.py` 语法检查通过，实测 `/applist`、`/launch`、`/cancel` 均返回 200；`--dry-run` 输出固定 9 步计划。
- 会话：`/launch` 返回 200；RTSP 握手完成；控制、视频、音频、输入四条流均建立；收到首帧视频与音频。
- 宿主可观测：相对移动 `dx=150` 命中；绝对定位产生大范围位移；笔事件表现为 stylus 按钮 1+3。
- 未捕获：鼠标按键、垂直/水平滚轮、键盘、触摸。三次采集（09:55、09:56、09:58）均未出现对应宿主事件；焦点受控采集开始时 `xev` 在前台，会话启动后焦点回到 IDE，`xev` 未记录事件，XI2 raw 也未捕获。
- 启动方式：使用 `tests/input-probe/sunshine_client.py`；本机 `curl` 无法加载客户端证书（运行环境拒绝读取密钥文件），故未用 curl。`applist`、`launch`、`cancel` 均返回 200。
- 契约一致性检查：通过（参数校验、9 步顺序、退出码、未验证/未执行语义、密钥不落输出、会话关闭）。
- 环境回滚：Sunshine 配对列表已恢复为 4 个既有设备；测试证书、临时 GUI 与观测进程已清理。
- 资产化（BIN 输入 033）：`sunshine_client.py`、`xi_observer.c`、`state_poller.c` 已进入 `tests/input-probe/` 并各自建立契约；失败的一次性观测器（`x_grab_observer.c`、`x_record_observer.c`）不入库。
- 操作手册：[`tests/input-probe/README.md`](../../../tests/input-probe/README.md)，含证书准备、受信列表备份/恢复、构建、启动、观测与回滚步骤。
- 修正：测试期间焦点被 IDE 抢占，注入字符曾在 `main.c` 的 `serverAddress` 后插入 `aa`；已删除并重新编译通过，`--dry-run` 正常。
- 验收：增量 2（验证工具与资产化）已由用户确认完成（2026-12-05，BIN 输入 034）；B 表剩余端到端项仍待闭合，不作为本增量的验收前提。
- 结论：工具交付完成；相对/绝对移动与笔已验证，按键/滚轮/键盘/触摸端到端未闭合，B 表不得据此宣称“已验证”。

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
| 2026-12-05 | 代码交付 | 头脑风暴 | 用户指出 B 未做端到端验证，要求先出验证方案再执行（BIN 输入 025–028） |
| 2026-12-05 | 头脑风暴 | 产品设计 | 用户确认载体与范围（Gamepad 不纳入），要求先产品设计再契约（BIN 输入 029–030） |
| 2026-12-05 | 产品设计 | 代码契约 | 用户确认产品设计并要求直接出契约（BIN 输入 031） |
| 2026-12-05 | 代码契约 | 代码交付 | 用户确认单文件方案与契约，直接下达执行指令（BIN 输入 032） |
| 2026-12-05 | 代码交付 | 头脑风暴 | 增量 2 验收完成，回到 B 端到端验证；用户选择设备级采集（BIN 输入 034–035） |
