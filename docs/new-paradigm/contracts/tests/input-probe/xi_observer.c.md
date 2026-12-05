# XI2 原始输入观测器（`xi_observer.c`）代码契约

> 文档状态：生效
> 目标代码文件：`tests/input-probe/xi_observer.c`
> 所属产品能力：Sunshine 端到端报文验证
> 上位依据：《代码契约规则》、[ITR-20261205-001](../../../iterations/ITR-20261205-001-MoonlightQuest客户端.md) §二 增量 2
> 适用范围：本机 X11/XWayland 环境下的输入观测
> 下位产物：实现代码、冒烟结果
> 变更依据：[`BIN-20261205-001-MoonlightQuest客户端.md`](../../../inputs/BIN-20261205-001-MoonlightQuest客户端.md) · 输入 025–033

## 文件定位

- 文件角色：C 命令行观测器，依赖 X11 与 XInput2。
- 所属组件：Sunshine 输入协议验证（`tests/input-probe`）。
- 核心对象：根窗口上的 XI2 raw 事件流。
- 协作对象：与探针并行运行，提供焦点无关的宿主输入证据。

## 作用

在指定秒数内记录所有主设备的原始移动、按键与按钮事件，按行输出设备、来源与明细，不依赖窗口焦点。

## 职责边界

负责：
- 选择 `XI_RawMotion`、`XI_RawButtonPress/Release`、`XI_RawKeyPress/Release`。
- 启动时输出设备清单，运行中输出原始事件，结束时输出事件总数。

不负责：
- 注入输入、抓取焦点或修改宿主状态。
- 判断事件来自哪个业务动作；由调用方按时间戳对齐。
- 覆盖原生 Wayland 客户端未交给 XWayland 的事件。

## 外部操作

`main(seconds) -> ExitCode`

- 位置参数 `seconds`：观测时长，默认 20。
- stdout：设备清单、`observer ready`、事件行、`observer done events=<N>`。
- 事件行格式：
  - 移动：`<epoch> type=RawMotion device=<id> source=<id> dx=<x> dy=<y>`
  - 按键/按钮：`<epoch> type=Raw<...> device=<id> source=<id> detail=<n>`

## 稳定错误

- 退出码 `2`：无法打开 display 或缺少 XInput 扩展。
- 退出码 `0`：正常结束。

## 跨文件依赖

无受治理的目标代码文件依赖；依赖系统 X11、XInput2 开发库与运行库。

## 整体保证

- 使用 `XIAllMasterDevices` 与根窗口选择，不依赖焦点。
- 时间戳为 Unix epoch 秒，保留微秒。
- 不产生输入事件，不写文件，不修改任何配置。
- 原始事件缺失只能证明“未观测到”，不能单独证明“未注入”；结论需与其它观测方式交叉验证。
