# Sunshine 输入报文验证 探针程序（`main.c`）代码契约

> 文档状态：生效
> 目标代码文件：`tests/input-probe/main.c`
> 所属产品能力：Sunshine 端到端报文验证
> 上位依据：《代码契约规则》、[ITR-20261205-001](../../../iterations/ITR-20261205-001-MoonlightQuest客户端.md) §二 增量 2 产品设计
> 适用范围：本机命令行验证工具的外部可观察行为
> 下位产物：对应实现代码、测试及契约一致性检查结果
> 变更依据：[`BIN-20261205-001-MoonlightQuest客户端.md`](../../../inputs/BIN-20261205-001-MoonlightQuest客户端.md) · 输入 025–031

## 文件定位

- 文件角色：本机命令行验证工具，单文件 C 程序。
- 所属组件：Sunshine 输入协议验证（`tests/input-probe`）。
- 核心对象：一次最小串流会话、9 类输入交互步骤与逐步结果输出。
- 协作对象：仓库子模块 `moonlight-common-c`（传输、RTSP、控制流与加密）；调用方提供的 `/launch` 结果与宿主侧观测工具。

## 作用

在本机建立一次最小 Moonlight 串流会话，按固定顺序发送 9 类脚本化输入，逐行输出每一步的接口、magic、参数、时间与结果，使开发者无需 Quest 手柄即可核对 Sunshine 报文语义与宿主行为。

## 职责边界

负责：
- 解析并校验命令行参数。
- 用调用方提供的 RTSP 会话与密钥建立连接。
- 按固定顺序发送 9 类交互，输出每步结构化结果。
- 建立会话成功后，无论成功或失败都关闭会话。
- 区分“步骤失败”和“宿主不支持”。

不负责：
- 调用 `/launch`、`/cancel` 或管理 Sunshine 配对，这些由调用方用 `curl` 完成。
- 观测宿主光标与 X 事件，这些由 `xdotool`、`xev` 完成。
- 修改产品代码、串流协议或 Sunshine。
- 发送 Gamepad 报文。

## 外部操作

`main(request: ProbeRequest) -> ExitCode`

- 输入条件：`serverAddress`、`rtspSessionUrl`、`riKey`、`riKeyId` 非空且合法。
- 输出语义：stdout 逐行输出步骤与结果；stderr 输出诊断；退出码见“稳定错误”。
- 操作级错误：参数非法、会话建立失败、步骤发送失败。

`emitStep(step: StepResult) -> line`

- 每组交互发送前输出一行：序号、交互名、接口、magic、参数、UTC 时间。
- 发送后输出一行结果：`通过`、`失败`或`未验证`，并附原因。

## 公共类型

`ProbeRequest`
- `serverAddress`：主机名或 IP。
- `rtspSessionUrl`：`/launch` 返回的 `sessionUrl0`。
- `riKey`：16 字节，32 位十六进制。
- `riKeyId`：uint32。
- `width` / `height` / `fps`：正整数，默认 1920 / 1080 / 60，须与 `/launch` 的 mode 一致。
- `stepDelayMs`：正整数，步骤间隔。
- `dryRun`：布尔值，只打印计划步骤，不建立连接。

`StepResult`
- `index`：1–9。
- `interaction`：固定交互名。
- `api`：输入接口名。
- `magic`：协议 magic。
- `params`：接口参数。
- `outcome`：`通过`、`失败`或`未验证`。
- `reason`：失败或未验证的原因。

`ExitCode`
- `0`：全部步骤执行完成（含“未验证”）。
- `2`：参数非法。
- `3`：会话建立失败。
- `4`：步骤发送失败。

## 稳定错误

- `PROBE_INVALID_ARGS`：缺少或非法参数。
- `PROBE_CONNECT_FAILED`：RTSP 或控制流建立失败。
- `PROBE_STEP_FAILED`：发送接口返回失败且不是 `LI_ERR_UNSUPPORTED`。
- `PROBE_UNSUPPORTED`：宿主不支持该项；输出“未验证”，不作为失败。

## 跨文件依赖

无受治理的目标代码文件依赖。本文件复用未受治理的第三方子模块 `moonlight-common-c` 的公开连接与输入 API；该子模块的行为不由本契约保证。

## 整体保证

- 步骤顺序固定为 1–9，不得跳过已支持项；出现硬失败时停止后续步骤并标记“未执行”。
- 每步至少输出一行，字段完整、单行、可解析。
- 触摸与笔必须先检查宿主 feature flags；不支持时输出“未验证”，禁止标记“通过”。
- 任何输出不得包含 `riKey`、证书私钥或其他会话密钥。
- 建立会话成功后，所有退出路径都关闭会话。
- 不修改产品代码、串流协议或 Sunshine 配置。
- `dryRun` 不建立连接、不发送报文，只输出计划步骤。

## 按需扩展

场景：固定步骤序列为相对鼠标、绝对鼠标、左/中/右键、侧键 X1/X2、垂直滚轮、水平滚轮、键盘、触摸、笔，共 9 步；每步可包含多个同语义动作，结果按该步整体判定。
