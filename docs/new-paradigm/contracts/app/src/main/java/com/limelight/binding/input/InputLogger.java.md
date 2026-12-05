# 输入诊断 日志记录器（`InputLogger.java`）代码契约

> 文档状态：生效
> 目标代码文件：`app/src/main/java/com/limelight/binding/input/InputLogger.java`
> 所属产品能力：Quest 手柄输入诊断
> 上位依据：《代码契约规则》、[ITR-20261205-001](../../../../../../../../../iterations/ITR-20261205-001-MoonlightQuest客户端.md) 产品设计
> 适用范围：debug 构建中手柄输入事件的日志格式化与输出
> 下位产物：对应实现代码、测试及契约一致性检查结果
> 变更依据：[`BIN-20261205-001-MoonlightQuest客户端.md`](../../../../../../../../../inputs/BIN-20261205-001-MoonlightQuest客户端.md) · 输入 009–023

## 文件定位

- 文件角色：输入诊断的日志记录器，只负责格式化与输出。
- 所属组件：Android 客户端输入处理（binding/input）。
- 核心对象：Android `InputDevice`、`KeyEvent`、`MotionEvent` 与鼠标模拟派生状态。
- 协作对象：`Game`、`ControllerHandler` 与 logcat。

## 作用

在 debug 构建中，把手柄设备能力、按键、轴、触摸板、指针来源与鼠标模拟状态写成统一格式的单行日志，使开发者能用 `adb logcat -s MQInput` 复现并分析 Quest 输入问题；release 构建不产生这些日志。

## 职责边界

负责：
- 判断当前构建是否输出日志。
- 按固定字段顺序格式化并输出设备、按键、轴、触摸板与状态事件。
- 保证记录过程不改变事件对象、不影响输入处理结果。

不负责：
- 采集输入、判断按键语义或计算轴映射，这些由 `ControllerHandler` 负责。
- 记录键盘文本、画面、网络内容，或落盘、上报日志。

## 外部操作

- `isEnabled() -> boolean`：当前构建是否输出日志。
- `logEntry(kind: KEY|MOTION, event: InputEvent, handled: boolean) -> void`：记录事件到达 Moonlight 处理入口后的原始事件与消费结果，前缀 `entry`；字段见“按需扩展”的完整字段表。
- `logDispatch(kind: KEY|MOTION, event: InputEvent) -> void`：在 Activity 分发入口记录所有交付到应用窗口的事件，前缀 `dispatch`；不承诺 `handled`，用于与 `entry` 行成对判断“是否到达应用”和“是否被处理”。
- `logDevice(event: ADDED|REMOVED|CHANGED, device: InputDevice) -> void`
- `logKeyEvent(event: KeyEvent, handled: boolean) -> void`
- `logMotionEvent(event: MotionEvent, handled: boolean) -> void`：语义与 MOTION 入口一致，设备为空时仍输出。
- `logMouseEmulation(active: boolean, controllerIndex: int) -> void`
- `logSendMouse(action: MOVE|BUTTON|SCROLL|POSITION, value1: int, value2: int, value3: int) -> void`：记录下发到主机的鼠标动作。

- 输入条件：`isEnabled()` 为 true 且 `event` 非空时才输出；MOTION 入口不得因 `getDevice()` 为空而跳过。
- 输出语义：每次调用最多产生一行日志，tag 固定为 `MQInput`，字段顺序固定。
- 操作级错误：无；任何格式化或输出异常不得传播给调用方。

## 公共类型

无跨操作共享的自定义类型；操作输入直接使用 Android 原生类型。

## 稳定错误

无。本文件不得产生可观察的输入处理错误。

## 跨文件依赖

无。仅使用 Android 平台 API 与生成的 `BuildConfig.DEBUG`。

## 整体保证

- release 构建中所有操作不输出日志，且不改变输入处理结果。
- 每条日志单行、tag 固定、字段顺序固定，可通过 `adb logcat -s MQInput` 完整过滤。
- MOTION 入口对每个事件输出一行；`getDevice()` 为空时仍输出，不得静默丢弃。
- 同一事件可产生一对 `dispatch` 与 `entry` 行，前缀用于区分到达与处理结果。
- 字段缺失时输出 `-` 占位，禁止省略字段或因字段为空提前返回。
- 任意输入、空值或格式化失败都不会抛出异常、阻塞调用线程或修改调用方对象。
- 不输出键盘文本内容。

## 按需扩展

日志字段（缺失值统一输出 `-`，字段不得省略，保证一行可解析）：
- 按键：前缀、`dev`、`name`、`src`、`code`、`action`、`scan`、`meta`、`repeat`、`flags`、`eventTime`、`downTime`、`handled`（仅 `entry` 行）。
- motion：前缀、`dev`、`name`、`src`、`action`、`actionIndex`、`pointerCount`、`buttonState`、`flags`、`edgeFlags`、`toolType`、`x`、`y`、`rawX`、`rawY`、`pressure`、`AXIS_VSCROLL`、`AXIS_HSCROLL`、其余所有非零轴、`eventTime`、`downTime`、`handled`（仅 `entry` 行）。
- 设备：`dev`、`name`、`descriptor`、`vendorId`、`productId`、`sources`、`keyboardType`、轴名与范围。
- 状态：`mouseEmulation`、`controllerIndex`。
- 下发：`send mouse`、动作、坐标/按键/滚动值。
