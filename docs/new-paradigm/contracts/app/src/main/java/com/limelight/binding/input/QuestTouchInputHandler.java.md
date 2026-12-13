# 输入处理 Quest 指针映射器（`QuestTouchInputHandler.java`）代码契约

> 文档状态：生效
> 目标代码文件：`app/src/main/java/com/limelight/binding/input/QuestTouchInputHandler.java`
> 所属产品能力：Quest 手柄输入处理
> 上位依据：《代码契约规则》、[ITR-20261205-007](../../../../../../../../../iterations/ITR-20261205-007-点按防抖.md) 与 [ITR-20261212-001](../../../../../../../../../iterations/ITR-20261212-001-长按右键与键盘状态同步.md) 产品设计
> 适用范围：Quest/vrshell 注入到 2D 应用的指针、点击、滚轮与握把事件到主机鼠标动作的转换
> 下位产物：对应实现代码、测试及契约一致性检查结果
> 变更依据：[`BIN-20261205-007-点按防抖.md`](../../../../../../../../../inputs/BIN-20261205-007-点按防抖.md) · 输入 001–003；[`BIN-20261212-001-长按右键与键盘状态同步.md`](../../../../../../../../../inputs/BIN-20261212-001-长按右键与键盘状态同步.md) · 输入 002–003

## 文件定位

- 文件角色：Quest 注入指针输入的专用映射器。
- 所属组件：Android 客户端输入处理（binding/input）。
- 核心对象：无 `InputDevice` 的 `MotionEvent`，以及主机鼠标位置、按键与滚轮动作。
- 协作对象：`Game`（调用方，实现 `MouseSink`）、`InputLogger`（诊断日志）。

## 作用

把 Quest 指针悬停、扳机点击、长按、摇杆滚动与握把第二触点转换为主机绝对光标、左中右键和滚轮动作，使 Quest 手柄无需 Start 键即可操作串流桌面。

## 职责边界

负责：
- 识别 `InputDevice` 为空的注入指针与滚动事件。
- 把悬停与移动转为绝对光标位置，把主触点按下/抬起转为左键，把第二触点转为中键，把 `ACTION_SCROLL` 转为高精度滚轮。
- 把主触点按住不动超过长按阈值的操作转为右键点击；长按后忽略移动，抬起时释放右键。
- 主触点按下后位移未超过系统触摸阈值时抑制光标下发，超过后恢复并保持拖拽。
- 在抓取结束或设备取消时释放本处理器按下的按键。

不负责：
- B/Y 的 `KEYCODE_BACK` 到右键转换，沿用 `Game` 既有分支。
- 真实触摸屏、鼠标、键盘、标准手柄事件。
- 协议编码与网络发送，这些由 `NvConnection` 负责。

## 外部操作

- `QuestTouchInputHandler(mouseSink: MouseSink, streamView: View) -> instance`
- `handleMotionEvent(event: MotionEvent) -> boolean`
- `releaseAll() -> void`

- 输入条件：指针事件须满足 `getDevice() == null`、`getDeviceId() > 0`、`SOURCE_TOUCHSCREEN`、`TOOL_TYPE_FINGER`；滚动事件须满足 `getDeviceId() == -1` 且动作为 `ACTION_SCROLL`。
- 输出语义：返回 `true` 表示事件已被消费；返回 `false` 表示不属于 Quest 注入输入，调用方继续原路径。
- 释放语义：`releaseAll()` 幂等，释放全部已按下按键并清空设备状态。

## 公共类型

`MouseSink`
- `sendMousePosition(x: short, y: short, referenceWidth: short, referenceHeight: short) -> void`
- `sendMouseButtonDown(button: byte) -> void`
- `sendMouseButtonUp(button: byte) -> void`
- `sendMouseHighResScroll(amount: short) -> void`
- `sendMouseHighResHScroll(amount: short) -> void`

- 语义：由调用方把鼠标动作交给实际串流发送端；本文件不持有发送端类型。

## 稳定错误

无。空事件或无效尺寸按不消费或不下发处理，不产生对外错误。

## 跨文件依赖

```yaml contract-dependencies
- target_source: app/src/main/java/com/limelight/binding/input/InputLogger.java
  target_contract: docs/new-paradigm/contracts/app/src/main/java/com/limelight/binding/input/InputLogger.java.md
  type: synchronous-call
  required: false
  interaction: 记录实际下发的鼠标动作
  failure: 日志失败或未启用时不得改变下发结果
```

目标方保证只在对应契约定义，本契约只引用，不复制。

## 整体保证

- 只消费注入指针（无设备）与 `dev=-1` 的滚动事件；真实设备事件返回 `false`，原输入路径不变。
- 同一按键不重复下发按下；每个按下都有对应抬起，`releaseAll()` 后不残留按键。
- 光标位置使用屏幕原始坐标减去串流视图屏幕原点，hover 与按下共享同一坐标空间。
- 光标位置限制在串流视图范围内；视图宽高无效时不发送位置。
- 主触点按下立即发送左键按下，不经过长按转右键或点击延迟。
- 主触点按住超过 650ms 且累计位移不超过 30px 时，先释放左键再按下右键；位移超过 30px 即取消长按，保持左键拖拽。
- 长按转右键后不再下发光标位置，抬起或取消时释放右键；`releaseAll()` 同时释放右键。
- 未进入长按的普通点按与拖拽行为不变。
- 左键按下后，相对按下点的位移未超过系统触摸阈值时不发送光标位置；超过后立即恢复发送，并在抬起前持续发送。
- 阈值内抬起不发送抬手位置，点击落点保持为按下时的光标位置；拖拽中抬起先发送最后位置再抬起左键。
- 拖拽一旦开始，回拉到阈值内仍继续发送位置，直到左键抬起。
- 第二触点按下/抬起映射为中键按下/抬起，不改变左键状态，也不受左键死区影响。
- 开启或关闭日志不改变任一返回值、事件顺序或下发内容。
