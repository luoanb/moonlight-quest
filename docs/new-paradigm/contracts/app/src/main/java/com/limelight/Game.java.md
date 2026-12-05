# 串流界面 输入入口与鼠标下发（`Game.java`）代码契约

> 文档状态：生效
> 目标代码文件：`app/src/main/java/com/limelight/Game.java`
> 所属产品能力：Quest 手柄输入处理与诊断
> 上位依据：《代码契约规则》、[ITR-20261205-001](../../../../../../../iterations/ITR-20261205-001-MoonlightQuest客户端.md) 与 [ITR-20261205-002](../../../../../../../iterations/ITR-20261205-002-MoonlightQuest输入映射.md) 产品设计
> 适用范围：串流界面对按键、运动与指针事件的入口分发，以及鼠标事件向主机的下发
> 下位产物：对应实现代码、测试及契约一致性检查结果
> 变更依据：[`BIN-20261205-001-MoonlightQuest客户端.md`](../../../../../../../inputs/BIN-20261205-001-MoonlightQuest客户端.md) · 输入 009–023；[`BIN-20261205-002-MoonlightQuest输入映射.md`](../../../../../../../inputs/BIN-20261205-002-MoonlightQuest输入映射.md) · 输入 003

## 文件定位

- 文件角色：串流界面的主 Activity，同时是输入入口与鼠标下发点。
- 所属组件：Android 客户端串流界面。
- 核心对象：Android `KeyEvent`、`MotionEvent`，以及发往主机的鼠标移动、按键、滚轮与位置事件。
- 协作对象：`ControllerHandler`（手柄事件处理）、`QuestTouchInputHandler`（Quest 注入指针映射）、`InputLogger`（诊断日志）、`NvConnection`（事件发送）。

## 作用

接收系统交付给串流界面的按键、运动与指针事件，按 Quest 指针、手柄、键盘与鼠标路径分发，并把鼠标动作下发到主机；在 debug 构建中记录入口事件与下发动作，供定位 Quest 输入链路问题。

## 职责边界

负责：
- 在 `handleKeyDown`、`handleKeyUp`、`handleMotionEvent` 入口记录事件与最终消费结果。
- 在抓取输入时，把 Quest 注入的指针、点击、滚轮与握把事件优先交给 `QuestTouchInputHandler`；虚拟控制器配置模式除外。
- 在抓取结束时释放 `QuestTouchInputHandler` 已按下的按键。
- 在 `dispatchKeyEvent`、`dispatchGenericMotionEvent`、`dispatchTouchEvent` 三个分发级入口记录所有交付到 Activity 的按键、运动与触摸事件；这三个方法与 `streamView.setOnCapturedPointerListener` 的 `onCapturedPointer` 共同构成完整 UI 输入入口集合，覆盖 hover、滚动、未消费事件、`ACTION_MULTIPLE` 与指针捕获。
- `onCapturedPointer` 已通过 `handleMotionEvent` 记录 `entry` 行，不重复新增入口。
- 保持非 Quest 事件与虚拟控制器配置模式的原分发顺序与返回值语义。
- 在鼠标移动、按键、滚轮与位置下发处记录实际发送值。

不负责：
- 手柄按键语义与轴映射，这些由 `ControllerHandler` 负责。
- 日志启用判断与格式化，这些由 `InputLogger` 负责。
- 协议编码与网络发送，这些由 `NvConnection` 负责。

## 外部操作

- `handleKeyDown(event: KeyEvent) -> boolean`
- `handleKeyUp(event: KeyEvent) -> boolean`
- `handleMotionEvent(view: View, event: MotionEvent) -> boolean`
- `dispatchKeyEvent(event: KeyEvent) -> boolean`：先记录分发级事件，再按原路径交给 `super`；返回值不变。
- `dispatchGenericMotionEvent(event: MotionEvent) -> boolean`：先记录分发级事件，再按原路径交给 `super`；返回值不变。
- `dispatchTouchEvent(event: MotionEvent) -> boolean`：先记录分发级事件，再按原路径交给 `super`；返回值不变。
- `mouseMove(deltaX: int, deltaY: int) -> void`
- `mouseButtonEvent(buttonId: int, down: boolean) -> void`
- `mouseVScroll(amount: byte) -> void`
- `mouseHScroll(amount: byte) -> void`

- 输出语义：布尔返回值表示事件是否被串流界面消费；`false` 允许上层继续处理。
- 下发语义：鼠标操作发送到当前 `NvConnection`；未连接时行为保持现状。

## 公共类型

无新增公开自定义类型；继续使用 Android 原生输入类型与既有鼠标按钮常量。

## 稳定错误

无。日志记录失败不得改变任何输入返回值或下发行为。

## 跨文件依赖

```yaml contract-dependencies
- target_source: app/src/main/java/com/limelight/binding/input/ControllerHandler.java
  target_contract: docs/new-paradigm/contracts/app/src/main/java/com/limelight/binding/input/ControllerHandler.java.md
  type: synchronous-call
  required: true
  interaction: 将手柄按键与运动事件交给手柄处理器，并取得是否消费
- target_source: app/src/main/java/com/limelight/binding/input/QuestTouchInputHandler.java
  target_contract: docs/new-paradigm/contracts/app/src/main/java/com/limelight/binding/input/QuestTouchInputHandler.java.md
  type: synchronous-call
  required: true
  interaction: 分发 Quest 注入指针与滚动事件，并在抓取结束时释放按键
- target_source: app/src/main/java/com/limelight/binding/input/InputLogger.java
  target_contract: docs/new-paradigm/contracts/app/src/main/java/com/limelight/binding/input/InputLogger.java.md
  type: synchronous-call
  required: false
  interaction: 在输入入口与鼠标下发处记录诊断日志
  failure: 日志失败或未启用时不得改变事件分发与下发结果
```

目标方保证只在对应契约定义，本契约只引用，不复制。

## 整体保证

- 开启或关闭日志不改变任一输入操作的返回值、分发顺序或下发内容。
- Quest 注入事件在通用触摸路径之前被消费；非 Quest 事件与虚拟控制器配置模式的原路径不变。
- 抓取结束时释放 Quest 映射器按下的全部按键，不向主机留下悬挂按钮。
- 入口日志覆盖按键、指针与运动事件，并包含 `flags`、`source`、设备与消费结果。
- 分发级日志在 View 分发前输出；按键、运动、触摸三类事件均须记录，hover、滚动、未消费事件与 `ACTION_MULTIPLE` 也必须可见。
- 指针捕获期间的事件由 `onCapturedPointer` 记录，不得因未经过 `dispatchGenericMotionEvent` 而遗漏。
- 4 个入口共用同一套日志字段，不得各自裁剪。
- 下发日志与真实发送的鼠标动作一一对应，不记录未发送的动作。
- release 构建不产生 `MQInput` 日志。
