# 输入处理 手柄与触摸板处理器（`ControllerHandler.java`）代码契约

> 文档状态：生效
> 目标代码文件：`app/src/main/java/com/limelight/binding/input/ControllerHandler.java`
> 所属产品能力：Quest 手柄输入处理与诊断
> 上位依据：《代码契约规则》、[ITR-20261205-001](../../../../../../../../../iterations/ITR-20261205-001-MoonlightQuest客户端.md) 产品设计
> 适用范围：Android 手柄、触摸板与 USB 输入到 Moonlight 控制器/鼠标事件的转换，以及本次新增的输入日志调用
> 下位产物：对应实现代码、测试及契约一致性检查结果
> 变更依据：[`BIN-20261205-001-MoonlightQuest客户端.md`](../../../../../../../../../inputs/BIN-20261205-001-MoonlightQuest客户端.md) · 输入 009–012

## 文件定位

- 文件角色：输入处理组件的主处理器。
- 所属组件：Android 客户端输入处理（binding/input）。
- 核心对象：`InputDevice` 与设备上下文、`KeyEvent`、`MotionEvent`、控制器按键位与鼠标事件。
- 协作对象：`Game`（调用方）、`InputLogger`（本次新增）、`NvConnection`（事件发送端）。

## 作用

把手柄按键、摇杆、扳机、触摸板与鼠标模拟操作转换为主机可识别的控制器和鼠标事件；在 debug 构建中，把同一批输入事件与消费结果写成诊断日志，供分析 Quest 手柄兼容问题。

## 职责边界

负责：
- 识别手柄设备并维护每个设备的输入上下文。
- 处理按键按下/抬起、摇杆与扳机轴、触摸板事件和鼠标模拟模式切换。
- 在设备生命周期、按键、轴、触摸板与鼠标模式切换处调用 `InputLogger`。

不负责：
- 日志的启用判断、格式化和输出，这些由 `InputLogger` 负责。
- 用户配置界面、串流画面渲染与鼠标指针绘制。
- 协议编码与网络发送，这些由 `NvConnection` 负责。

## 外部操作

- `handleButtonDown(event: KeyEvent) -> boolean`
- `handleButtonUp(event: KeyEvent) -> boolean`
- `handleMotionEvent(event: MotionEvent) -> boolean`
- `tryHandleTouchpadEvent(event: MotionEvent) -> boolean`
- `onInputDeviceAdded(deviceId: int) -> void`
- `onInputDeviceRemoved(deviceId: int) -> void`
- `onInputDeviceChanged(deviceId: int) -> void`
- `toggleMouseEmulation() -> void`

- 输出语义：返回 `true` 表示事件已被手柄/触摸板路径消费；返回 `false` 时由 `Game` 回退到键盘或鼠标路径。
- 设备事件：新增时记录设备信息，移除时释放控制器编号与上下文，变更时迁移上下文状态。
- 鼠标模拟：切换当前设备的鼠标模拟状态，并通知使用者当前状态。

## 公共类型

无公开自定义类型；设备上下文与控制器编号仅在本文件内部使用。

## 稳定错误

无。无效或不认识的设备事件按现有路径忽略，不产生新的对外错误。

## 跨文件依赖

```yaml contract-dependencies
- target_source: app/src/main/java/com/limelight/binding/input/InputLogger.java
  target_contract: docs/new-paradigm/contracts/app/src/main/java/com/limelight/binding/input/InputLogger.java.md
  type: synchronous-call
  required: false
  interaction: 在设备、按键、轴、触摸板与鼠标模式切换处调用日志操作
  failure: 日志失败或未启用时不得改变事件处理结果
```

目标方保证只在 `InputLogger` 契约定义，本契约只引用，不复制。

## 整体保证

- 开启或关闭日志不改变任一输入操作的返回值、事件顺序或状态更新。
- 未识别设备、空上下文或设备移除后的事件仍按现有路径安全处理，不新增崩溃。
- 鼠标模拟状态切换只影响当前设备上下文，不改变其他手柄的状态。
- 控制器编号在设备移除后被释放，可被后续设备复用。
