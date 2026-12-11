# 串流画面视图 软键盘输入目标（`StreamView.java`）代码契约

> 文档状态：生效
> 目标代码文件：`app/src/main/java/com/limelight/ui/StreamView.java`
> 所属产品能力：串流画面显示、按请求宽高比布局、软键盘文本输入
> 上位依据：《代码契约规则》与 [ITR-20261205-005](../../../../../../../iterations/ITR-20261205-005-键盘实时输入.md)、[ITR-20261205-006](../../../../../../../iterations/ITR-20261205-006-软键盘输入模式.md) 产品设计
> 适用范围：串流画面的宽高比测量、按键预处理，以及作为输入法编辑目标接收文本；组合态只保留在本地
> 下位产物：对应实现代码与契约一致性检查结果
> 变更依据：[`BIN-20261205-005-键盘实时输入.md`](../../../../../../../inputs/BIN-20261205-005-键盘实时输入.md) · 输入 001–003；[`BIN-20261205-006-软键盘输入模式.md`](../../../../../../../inputs/BIN-20261205-006-软键盘输入模式.md) · 输入 003–008

## 文件定位

- 文件角色：串流画面视图，同时是输入法在串流界面的文本编辑目标。
- 所属组件：Android 客户端串流界面。
- 核心对象：Android `SurfaceView`、`InputConnection`、`EditorInfo`、`KeyEvent`。
- 协作对象：`Game`（通过 `InputCallbacks` 接收按键与文本并下发主机）。

## 作用

按请求分辨率显示串流画面并在需要时保持宽高比；把交付给画面的按键先交给串流界面处理；以标准输入法编辑目标身份接收软键盘的组合与提交文本，组合态只保留在本地，提交结果与特殊键实时转交串流界面，使主机只接收已确认文本，而不是等键盘关闭后一次性收到。

## 职责边界

负责：
- 按 `desiredAspectRatio` 测量画面尺寸；未设置时使用默认测量。
- 在输入法预处理阶段把按键交给 `InputCallbacks`，被消费时阻止默认处理。
- 声明自身为文本编辑目标，并提供输入连接。
- 在本地维护输入法组合文本；组合更新不转交 `InputCallbacks`。
- 把 `commitText` 的提交串一次性转交 `InputCallbacks`，并标明是否来自组合态。
- 在组合结束时把尚未提交的组合文本按一次提交转交。
- `deleteSurroundingText` 先扣减本地组合，只把超出组合的删除转交退格或前删键。
- 把输入法产生的无文本键（退格、回车、方向键等）转交 `InputCallbacks`。

不负责：
- 文本到主机的网络发送与抓取状态判断，这些由 `Game` 负责。
- 主机键盘布局转换，这些由 `KeyboardTranslator` 负责。
- 输入法自动弹出策略与显隐控制，这些由 `Game` 负责。
- 保存或显示已输入文本；视图不维护可见文本内容。

## 外部操作

- `setDesiredAspectRatio(aspectRatio: double) -> void`
- `setInputCallbacks(callbacks: InputCallbacks) -> void`
- `onKeyPreIme(keyCode: int, event: KeyEvent) -> boolean`：按键被回调消费时返回 `true`，否则交回默认实现。
- `onCheckIsTextEditor() -> boolean`：始终返回 `true`，表示可作为输入法编辑目标。
- `onCreateInputConnection(outAttrs: EditorInfo) -> InputConnection`：写入无建议、无全屏提取的编辑属性，并返回组合态本地缓冲的输入连接。
- `InputCallbacks.handleKeyUp(event: KeyEvent) -> boolean`
- `InputCallbacks.handleKeyDown(event: KeyEvent) -> boolean`
- `InputCallbacks.handleTextInput(text: String, fromComposition: boolean) -> boolean`
- `InputCallbacks.handleTextKey(androidKeyCode: int, down: boolean) -> boolean`

## 公共类型

- `InputCallbacks`：串流界面对按键与文本的处理入口，返回值表示是否消费；`fromComposition` 表示提交是否来自本地输入法组合态。

## 稳定错误

无。输入连接在未设置回调时不得抛出异常，只返回未消费。

## 跨文件依赖

```yaml contract-dependencies
- target_source: app/src/main/java/com/limelight/Game.java
  target_contract: docs/new-paradigm/contracts/app/src/main/java/com/limelight/Game.java.md
  type: synchronous-call
  required: true
  interaction: 转交提交文本并标明是否来自组合态，转交特殊键，并取得是否消费
  failure: 回调未设置时丢弃输入，不影响画面显示与按键预处理
```

目标方保证只在对应契约定义，本契约只引用，不复制。

## 整体保证

- 未设置宽高比时测量行为与标准 `SurfaceView` 一致。
- 组合文本不出视图：`setComposingText` 只更新本地组合，不产生回调。
- 每次提交串只转交一次；来自组合态的提交带 `fromComposition=true`，普通提交为 `false`。
- `finishComposingText` 将当前组合作为一次提交转交；组合为空时不产生回调。
- 创建新的输入连接时，已有未提交组合按一次提交转交，不静默丢弃。
- `commitText` 后本地组合清空；后续结束或再次提交不重复转交旧组合。
- 组合范围内的删除不产生主机退格；只有超出组合的删除才按退格或前删键转交。
- 输入法特殊键经 `handleTextKey` 转交，不再由视图自身消费。
- 视图不显示、不校验输入文本，也不改变输入法的语言与布局选择。
- 未设置 `InputCallbacks` 时任何输入操作都不抛出异常。
