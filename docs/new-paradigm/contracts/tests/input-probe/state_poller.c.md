# 全局输入状态轮询器（`state_poller.c`）代码契约

> 文档状态：生效
> 目标代码文件：`tests/input-probe/state_poller.c`
> 所属产品能力：Sunshine 端到端报文验证
> 上位依据：《代码契约规则》、[ITR-20261205-001](../../../iterations/ITR-20261205-001-MoonlightQuest客户端.md) §二 增量 2
> 适用范围：本机 X11/XWayland 环境下的输入观测
> 下位产物：实现代码、冒烟结果
> 变更依据：[`BIN-20261205-001-MoonlightQuest客户端.md`](../../../inputs/BIN-20261205-001-MoonlightQuest客户端.md) · 输入 025–033

## 文件定位

- 文件角色：C 命令行观测器，依赖 X11 与 XInput2。
- 所属组件：Sunshine 输入协议验证（`tests/input-probe`）。
- 核心对象：X 服务器的全局键盘状态与主指针状态。
- 协作对象：与探针并行运行，作为 raw 事件观测的补充。

## 作用

周期性查询全局键盘与指针状态，输出按键、按钮与坐标变化，不依赖窗口焦点。

## 职责边界

负责：
- 每 5 毫秒查询 `XQueryKeymap` 与 `XIQueryPointer`。
- 输出按键按下/抬起、按钮按下/抬起与指针坐标变化。

不负责：
- 记录事件来源设备、滚轮瞬时方向或原始增量。
- 注入输入或修改宿主状态。
- 判断事件归属；由调用方按时间戳对齐。

## 外部操作

`main(seconds) -> ExitCode`

- 位置参数 `seconds`：观测时长，默认 20。
- stdout：
  - 启动行：`<epoch> observer ready pointer=<id>`
  - 按键：`<epoch> KeyDown|KeyUp keycode=<n>`
  - 按钮：`<epoch> ButtonDown|ButtonUp button=<n>`（按钮号从 1 开始）
  - 移动：`<epoch> Motion x=<x> y=<y>`

## 稳定错误

- 退出码 `2`：无法打开 display 或没有主指针。
- 退出码 `0`：正常结束。

## 跨文件依赖

无受治理的目标代码文件依赖；依赖系统 X11、XInput2 开发库与运行库。

## 整体保证

- 只读查询，不获取焦点、不抓取设备、不注入输入。
- 按钮号按 X 逻辑按钮编号输出，从 1 开始。
- 采样间隔约 5 毫秒；瞬时滚轮点击可能无法体现为持续按钮状态。
- 状态缺失只能证明“未观测到”，不能单独证明“未注入”。
