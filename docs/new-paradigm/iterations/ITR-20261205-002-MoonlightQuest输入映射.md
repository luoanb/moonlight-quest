# ITR-20261205-002 MoonlightQuest输入映射

> 文档状态：待确认
> 迭代状态：代码交付
> 上位依据：《产品迭代规则》及[愿景](../product/愿景.md)
> 适用范围：Quest 控制器输入到 Sunshine 桌面行为的映射与客户端实现
> 下位产物：产品设计、文件级代码契约、实现与验收结果
> 原始输入：[`BIN-20261205-002-MoonlightQuest输入映射.md`](../inputs/BIN-20261205-002-MoonlightQuest输入映射.md) · 输入 001–003

> 输入链路证据沿用 [ITR-20261205-001](ITR-20261205-001-MoonlightQuest客户端.md) 及其[证据附件](ITR-20261205-001-输入链路验证证据.md)；旧迭代已停止追加。

## 一、头脑风暴

### 需求理解

- 为 Moonlight 新增一种“Quest Touch 指针设备”支持，使其可控制串流桌面。
- 先整理代码现状，再出技术契约，最后落地实现；不以期望行为冒充现状。
- 映射参考优质竞品，并保留平台无法提供的输入为限制。
- 不要求用户逐阶段确认；由 Agent 按原则自主决策并记录依据。

### 代码现状（as-is）

| 输入 | 当前应用路径 | 现状与缺口 |
|---|---|---|
| 指针 hover | `Game.handleMotionEventInternal` 进入手指分支，动作无匹配 | 返回未消费，不更新宿主光标 |
| 扳机 / A / X | 注入 `ACTION_DOWN/MOVE/UP`，走 `AbsoluteTouchContext` | 点击延迟 100ms，长按 650ms 转右键；A/X 与扳机不可区分 |
| B / Y | `KEYCODE_BACK`，source 为 `SOURCE_MOUSE`，`dev=-1` | `Game` 既有分支转右键（默认 `mouseNavButtons=false`） |
| 左摇杆 | `ACTION_SCROLL`，`AXIS_VSCROLL/HSCROLL` 约 ±0.16–0.34 | 手指分支未处理滚动，宿主不滚 |
| 握把 | 第二触点 `ACTION_POINTER_DOWN/UP` | `AbsoluteTouchContext` 把第二触点移动当纵向滚动 |
| 菜单 / Start | 无事件 | 普通 2D 模式不可达，需 Gamepad Mode 或外接手柄 |

### 事实、推断与假设

- [事实] Quest 指针事件无 `InputDevice`，设备号为 1048577–1048580；source 为 `SOURCE_TOUCHSCREEN`、toolType 为手指。
- [事实] 摇杆滚动 source 为 `0x2`、`dev=-1`；B/Y 为 `SOURCE_MOUSE + KEYCODE_BACK`。
- [假设] Sunshine 接收绝对坐标、按键与高精度滚轮；依据源码，E3 端到端未全部复验。
- [推断] 无法按 A/X/B/Y 键名映射，只能按事件类型、source、设备号与触点数量映射。

### 竞品参考

- [Virtual Desktop 控制器模式](https://xrguidebook.com/guides/virtual-desktop/)：指针瞄准控制光标、扳机选择、摇杆滚动、握把抓取/移动屏幕。
- [Meta 官方 2D 输入映射](https://github.com/meta-quest/agentic-tools/blob/main/skills/hz-android-2d-porting/references/input-adaptation.md)：指针 hover、扳机点击/拖拽、摇杆滚动、B 返回。
- 采纳原则：保留平台已给的指针/扳机/摇杆/B 语义；握把在串流桌面没有空间窗口可抓取，改映射为中键。

### 方案与决定

- 选定 M2：先 as-is，再 to-be；未知格留空，不用推断补齐。
- 用户确认 M2，并授权按“现状整理 → 技术契约 → 落地实现”自主完成、最终只检查结果（BIN-002 输入 003）。

### 非目标

- 不覆盖 Gamepad、体感、手部追踪与 VR 空间多屏。
- 不修改 Sunshine、串流协议或 Quest 系统输入映射。
- 不映射普通 2D 模式不可达的菜单/Start。

## 二、产品设计

### 目标、范围与非目标

- 目标：Quest 手柄在 2D 串流中可直接控制光标、点击、拖拽、滚轮与中键。
- 范围：新增 `QuestTouchInputHandler`，接入 `Game` 输入分发。
- 非目标：不新增用户设置项；不改变非 Quest 设备行为。

### 使用者行为（to-be）

| Quest 动作 | 应用可见事件 | 桌面行为 |
|---|---|---|
| 指向 / 移动 | `ACTION_HOVER_ENTER/MOVE` | 绝对光标移动，无需按键 |
| 扳机按下 / 松开 | `ACTION_DOWN` / `ACTION_UP` | 左键按下 / 抬起，按住移动即拖拽 |
| A / X | 注入点击，与扳机同路径 | 左键点击 |
| B / Y | `KEYCODE_BACK` | 右键点击（沿用既有） |
| 左摇杆 | `ACTION_SCROLL` | 垂直/水平高精度滚轮 |
| 握把 | 第二触点 `ACTION_POINTER_DOWN/UP` | 中键按下 / 抬起 |
| 菜单 / Start | 无事件 | 不映射；提示改用 Gamepad Mode/外接手柄 |

### 约束

- 仅识别 `event.getDevice()==null` 的注入事件，避免影响真实触摸屏、鼠标与手柄。
- 扳机立即左键，不再使用 100ms 点击延迟和 650ms 长按转右键。
- 光标坐标限制在串流视图内；抓取结束释放全部按键。
- 虚拟控制器配置模式下不接管指针，保留原有拖拽配置能力。

### 可验收条件

1. 不按扳机，仅移动指针即可移动主机光标。
2. 扳机按下立即左键按下，松开抬起；按住移动可拖拽。
3. 左摇杆上下、左右分别产生垂直、水平滚轮。
4. 握把第二触点按下/抬起产生中键按下/抬起。
5. B/Y 仍产生右键；菜单/Start 不产生错误输入。
6. 真实触摸屏、鼠标、键盘与标准手柄行为不变；虚拟控制器配置仍可用。
7. 构建、lint 与现有单测通过；抓取结束无悬挂按键。

### 产品设计影响

- 愿景：无影响——本迭代实现“Quest 手柄可按预期控制鼠标与桌面”，不改变目标用户与边界。
- 术语表、产品边界、产品形态、能力构成、flows：不适用——尚未建立；本次不引入新的长期业务概念。

### 阶段确认

- 用户不参与过程；按 BIN-002 输入 003 授权 Agent 自主决策，本阶段无阻断性待决策项。
- 日期：2026-12-05。

## 三、代码契约

| 受影响目标代码文件 | 文件级契约 | 动作 | 状态 |
|---|---|---|---|
| `app/src/main/java/com/limelight/binding/input/QuestTouchInputHandler.java` | [`QuestTouchInputHandler.java.md`](../contracts/app/src/main/java/com/limelight/binding/input/QuestTouchInputHandler.java.md) | 新建 | 生效 |
| `app/src/main/java/com/limelight/Game.java` | [`Game.java.md`](../contracts/app/src/main/java/com/limelight/Game.java.md) | 更新 | 生效 |

- 阻断性待决策：无。握把单独按下时的事件形态尚无样本，作为剩余风险记录，不阻断实现。
- 契约确认：按 BIN-002 输入 003 授权建立并生效。

## 四、代码交付

- 已批准实施计划：按 BIN-002 输入 003 的“落地实现”指令；只改上述两个文件。
- 实际变更：
  - 新增 `QuestTouchInputHandler`：识别无设备注入事件，映射 hover、左键、中键、滚轮；维护按设备按键状态并提供 `releaseAll()`。
  - 新增 `QuestTouchInputHandlerTest`：覆盖 hover、拖拽、滚轮、中键、释放、坐标偏移与非 Quest 事件。
  - `Game`：优先分发 Quest 注入事件（配置模式除外）；抓取结束与销毁时释放按键。
  - 修复：坐标跳变；滚轮识别改为 `dev=-1`。
- 项目原生检查：
  - `JAVA_HOME=/home/lab/android-dev/jdk17 ./gradlew :app:assembleNonRootDebug`：通过，APK 已产出。
  - `:app:lintNonRootDebug`：通过。
  - `:app:testNonRootDebugUnitTest`：通过，`InputLoggerTest` 10/10、`QuestTouchInputHandlerTest` 8/8。
- 真机冒烟：APK 已安装到 Quest 3（`2G97C5ZJ3D01WJ`）并启动 `com.limelight.debug`，进程存活，无 `AndroidRuntime` 崩溃；未做手柄交互复验。
- 指标检测：不适用——现有指标适配器只覆盖 JavaScript，无 Java/Android 适配器。
- 契约一致性：逐文件核对通过；`Game` 仅新增分发与释放，未改变既有键盘、手柄、鼠标路径；新处理器只消费无设备事件。
- 契约总览：不适用——生成器要求全部源码均有契约，仓库存在大量未治理存量源码，无法生成有效总览；未手工伪造。
- 剩余风险：
  - 握把单独按下可能表现为主触点，此时会映射为左键而非中键；组合按压已按第二触点处理。
  - B/Y 在部分系统路径仍可能触发面板返回；应用内已消费为右键。
  - 绝对坐标依赖串流视图铺满面板；极端 letterbox 布局可能有偏移。
  - 未做真机交互复验；需用户按验收条件检查。
- 未完成项：Quest 真机逐项交互验证与产品验收。
- 交付摘要：实现已完成并通过构建、lint 与现有单测；行为变化仅作用于 Quest 注入指针事件。

## 五、产品验收

- 验收依据：§二“可验收条件”1–7。
- 验收结论：待验收。
- 未接受项：无。
- 验收人：用户。
- 验收日期：待定。

## 六、状态历史

| 日期 | 原状态 | 新状态 | 人的确认或原因 |
|---|---|---|---|
| 2026-12-05 | — | 头脑风暴 | 旧迭代停止追加，映射另立本迭代（BIN-002 输入 001–002） |
| 2026-12-05 | 头脑风暴 | 产品设计 | 用户确认 M2 并授权自主执行（BIN-002 输入 003） |
| 2026-12-05 | 产品设计 | 代码契约 | 按输入 003 授权推进；产品设计无阻断项 |
| 2026-12-05 | 代码契约 | 代码交付 | 契约建立并实现；等待用户最终检查 |
