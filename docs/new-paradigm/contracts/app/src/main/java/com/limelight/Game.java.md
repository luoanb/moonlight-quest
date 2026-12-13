# 串流界面 输入入口、鼠标下发与回前台重连（`Game.java`）代码契约

> 文档状态：生效
> 目标代码文件：`app/src/main/java/com/limelight/Game.java`
> 所属产品能力：Quest 手柄输入处理、串流会话恢复、键盘呼出与软键盘文本下发
> 上位依据：《代码契约规则》、[ITR-20261205-001](../../../../../../../iterations/ITR-20261205-001-MoonlightQuest客户端.md)、[ITR-20261205-002](../../../../../../../iterations/ITR-20261205-002-MoonlightQuest输入映射.md)、[ITR-20261205-003](../../../../../../../iterations/ITR-20261205-003-串流回前台自动重连.md)、[ITR-20261205-004](../../../../../../../iterations/ITR-20261205-004-16比10分辨率与常驻键盘开关.md)、[ITR-20261205-005](../../../../../../../iterations/ITR-20261205-005-键盘实时输入.md) 、[ITR-20261205-006](../../../../../../../iterations/ITR-20261205-006-软键盘输入模式.md) 与 [ITR-20261212-001](../../../../../../../iterations/ITR-20261212-001-长按右键与键盘状态同步.md) 产品设计
> 适用范围：串流界面的输入入口与鼠标下发、Quest 停止/恢复时的会话自动重连、Quest 常驻键盘开关，以及软键盘提交文本的下发
> 下位产物：对应实现代码、测试及契约一致性检查结果
> 变更依据：[`BIN-20261205-001-MoonlightQuest客户端.md`](../../../../../../../inputs/BIN-20261205-001-MoonlightQuest客户端.md) · 输入 009–023；[`BIN-20261205-002-MoonlightQuest输入映射.md`](../../../../../../../inputs/BIN-20261205-002-MoonlightQuest输入映射.md) · 输入 003；[`BIN-20261205-003-串流自动重连.md`](../../../../../../../inputs/BIN-20261205-003-串流自动重连.md) · 输入 003；[`BIN-20261205-004-16比10分辨率与常驻键盘开关.md`](../../../../../../../inputs/BIN-20261205-004-16比10分辨率与常驻键盘开关.md) · 输入 003；[`BIN-20261205-005-键盘实时输入.md`](../../../../../../../inputs/BIN-20261205-005-键盘实时输入.md) · 输入 001–003；[`BIN-20261205-006-软键盘输入模式.md`](../../../../../../../inputs/BIN-20261205-006-软键盘输入模式.md) · 输入 003–008；[`BIN-20261212-001-长按右键与键盘状态同步.md`](../../../../../../../inputs/BIN-20261212-001-长按右键与键盘状态同步.md) · 输入 002–003

## 文件定位

- 文件角色：串流界面的主 Activity，同时是输入入口、鼠标下发点与串流恢复入口。
- 所属组件：Android 客户端串流界面。
- 核心对象：Android `KeyEvent`、`MotionEvent`，以及发往主机的鼠标移动、按键、滚轮与位置事件。
- 协作对象：`ControllerHandler`（手柄事件处理）、`QuestTouchInputHandler`（Quest 注入指针映射）、`InputLogger`（诊断日志）、`NvConnection`（事件发送）。

## 作用

接收系统交付给串流界面的按键、运动与指针事件，按 Quest 指针、手柄、键盘与鼠标路径分发，并把鼠标动作下发到主机；在 Quest 因摘戴头显或切后台而停止时保留重连意图，回到界面后自动重建并连接原主机；在 debug 构建中记录入口事件与下发动作，供定位 Quest 输入链路问题。

## 职责边界

负责：
- 在 `handleKeyDown`、`handleKeyUp`、`handleMotionEvent` 入口记录事件与最终消费结果。
- 在抓取输入时，把 Quest 注入的指针、点击、滚轮与握把事件优先交给 `QuestTouchInputHandler`；虚拟控制器配置模式除外。
- 在抓取结束时释放 `QuestTouchInputHandler` 已按下的按键。
- 在 `dispatchKeyEvent`、`dispatchGenericMotionEvent`、`dispatchTouchEvent` 三个分发级入口记录所有交付到 Activity 的按键、运动与触摸事件；这三个方法与 `streamView.setOnCapturedPointerListener` 的 `onCapturedPointer` 共同构成完整 UI 输入入口集合，覆盖 hover、滚动、未消费事件、`ACTION_MULTIPLE` 与指针捕获。
- `onCapturedPointer` 已通过 `handleMotionEvent` 记录 `entry` 行，不重复新增入口。
- 保持非 Quest 事件与虚拟控制器配置模式的原分发顺序与返回值语义。
- 在鼠标移动、按键、滚轮与位置下发处记录实际发送值。
- 在 Quest 上区分用户主动退出与系统导致的停止；前者正常结束，后者保留一次重连意图。
- 在回到前台时消费重连意图，重建 Activity 以复用原 Intent 参数重新连接。
- 在 `singleTask` 复用时用新的串流 Intent 替换旧参数，避免沿用上一次主机或应用。
- 在 Quest 串流界面显示常驻键盘开关，并把点击转换为键盘呼出/收起。
- 在画中画期间隐藏键盘开关，退出后仅对 Quest 恢复显示。
- 接收串流视图转交的软键盘文本与特殊键，按当前输入抓取状态实时下发到主机。
- 保持串流视图焦点；以应用内状态记录键盘可见性并显式显示/隐藏系统输入法；BACK 被消费后把键盘状态同步为关闭，并显式隐藏输入法以保持后续显示请求有效。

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
- `onStop() -> void`：用户主动退出时按原逻辑结束；Quest 非主动停止时结束连接、保留一次重连意图且不结束 Activity。
- `onStart() -> void`：存在重连意图时清除并触发 Activity 重建。
- `onNewIntent(intent: Intent) -> void`：`singleTask` 复用时更新当前 Intent；若界面已获得焦点则重建，否则留给 `onStart()` 重建。
- `shouldAutoReconnect() -> boolean`：判断是否满足 Quest、非 finishing、非配置变更、非重连重建中、非画中画、曾连接成功且未显示失败等条件。
- `isQuestDevice() -> boolean`：以 `Build.MANUFACTURER=Oculus` 判断是否 Quest。
- `toggleKeyboard() -> void`：保持串流视图焦点，按应用内键盘可见状态显式显示或隐藏系统输入法。
- `handleTextInput(text: String, fromComposition: boolean) -> boolean`：把软键盘提交文本下发到主机；`fromComposition=true` 时整段文本一次直接下发，不经过按键模拟；否则按键模拟下可映射字符转按键事件、无法映射的连续字符一次直接下发，文本直发下整段直接发送；未连接或未抓取输入时不发送并返回 `false`。
- `handleTextKey(androidKeyCode: int, down: boolean) -> boolean`：把软键盘产生的无文本键按既有按键语义下发；未连接或未抓取输入时不发送并返回 `false`。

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

## 运行约束

- `Game` 的 `AndroidManifest.xml` 配置不得声明 `android:noHistory="true"`；否则 Activity 一旦停止即被系统 finish，`onStart()` 重连路径不可用。
- 保留 `android:excludeFromRecents="true"`，避免串流界面进入最近任务。
- 用户主动退出仍通过 `finish()` 结束；非主动停止才保留 Activity。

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
- 只有 Quest（`Build.MANUFACTURER=Oculus`）、非用户主动退出、非配置变更、非重连重建中、非画中画且曾连接成功时，才保留重连意图。
- 重连意图只消费一次；用户主动退出、连接失败提示或非 Quest 设备不得触发自动重连。
- 自动重连复用原 Intent 的 host、端口、appId、证书与 uniqueId，不修改这些参数。
- 自动重连与重建期间的停止不显示延迟 Toast、不重置墓碑计数，也不取消重建。
- 重建后的连接失败按原有失败路径结束，不因自动重连产生循环。
- `singleTask` 复用收到新 Intent 时，后续重连使用新 Intent 的主机、端口、appId、证书与 uniqueId，不残留旧参数。
- 键盘开关仅在 Quest 显示；非 Quest 不显示且不改变原输入路径。
- 键盘开关在画中画期间隐藏，退出画中画后按设备类型恢复。
- 点击键盘开关只切换系统输入法显示状态，不向主机发送额外按键或鼠标事件。
- 键盘可见性由应用维护：显示/隐藏请求后按下一次点击期望切换；系统在 BACK 时收起面板后，应用在消费 BACK 的分支把状态置为关闭并调用隐藏，保证下一次点击重新显示而不是再次隐藏。
- 软键盘提交文本按到达顺序下发，不等待键盘关闭或输入结束。
- 来自本地输入法组合态的提交整段直接下发，不经过按键模拟。
- 非组合提交在按键模拟下把可映射字符转成按键事件，使主机输入法自行组合并显示候选词；无法映射的连续字符合并为一次文本下发。
- 文本直发模式下整段文本直接下发，不触发主机输入法组合态。
- 按键模拟保留字符所需的大小写、Ctrl、Alt 修饰状态。
- 同一段提交只下发一次，不得与已下发的组合内容重复。
- Unicode 代理对按码点处理，不得拆成两个字符下发。
- 软键盘特殊键与物理键盘按键走同一套语义，退格每次只删除一个字符。
- 未连接或未抓取输入时，软键盘文本与特殊键都不下发。
