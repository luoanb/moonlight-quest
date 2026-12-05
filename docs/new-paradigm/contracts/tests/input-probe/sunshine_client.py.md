# Sunshine 控制面客户端（`sunshine_client.py`）代码契约

> 文档状态：生效
> 目标代码文件：`tests/input-probe/sunshine_client.py`
> 所属产品能力：Sunshine 端到端报文验证
> 上位依据：《代码契约规则》、[ITR-20261205-001](../../../iterations/ITR-20261205-001-MoonlightQuest客户端.md) §二 增量 2
> 适用范围：本机验证时调用 Sunshine 控制面接口的外部行为
> 下位产物：实现代码、冒烟结果
> 变更依据：[`BIN-20261205-001-MoonlightQuest客户端.md`](../../../inputs/BIN-20261205-001-MoonlightQuest客户端.md) · 输入 025–033

## 文件定位

- 文件角色：Python 3 命令行客户端，仅用标准库。
- 所属组件：Sunshine 输入协议验证（`tests/input-probe`）。
- 核心对象：一次 `/applist`、`/launch` 或 `/cancel` 请求及其输出。
- 协作对象：带客户端证书的本地 Sunshine；下游读取 `RIKEY`、`RIKEYID`、`SESSION` 的探针程序。

## 作用

用客户端证书访问 Sunshine 控制面，完成应用列表查询、会话启动与会话取消，并为探针输出所需的会话参数。

## 职责边界

负责：
- 用 `--cert`、`--key` 建立 HTTPS 连接。
- 构造并发送 `/applist`、`/launch`、`/cancel` 请求。
- 输出 HTTP 状态、响应体和启动参数。

不负责：
- 生成证书、加入 Sunshine 配对列表或重启服务。
- RTSP 握手、控制流与输入报文发送。
- 观测宿主输入行为。

## 外部操作

`applist() -> output`：请求 `/applist?uniqueid=<id>`，输出状态与响应体。

`launch(appid, width, height, fps) -> output`：生成随机 `rikey` 与 `rikeyid`，请求 `/launch`，输出状态、响应体，并在成功时输出三行启动参数。

`cancel() -> output`：请求 `/cancel?uniqueid=<id>`，输出状态与响应体。

命令行公共参数：`--host`、`--port`、`--cert`、`--key`、`--uniqueid`、`--timeout`。

## 输出约定

- 第一行固定为 `status <HTTP状态码>`。
- 随后输出响应原文。
- `launch` 成功时追加三行：`RIKEY=<32位十六进制>`、`RIKEYID=<十进制>`、`SESSION=<sessionUrl0>`。
- 错误写 stderr，退出码 `2`；成功退出码 `0`。

## 跨文件依赖

无受治理的目标代码文件依赖。输出格式由探针运行手册使用，不作为库接口。

## 整体保证

- 不校验服务端证书（本地自签场景），但必须携带客户端证书。
- `launch` 的 `mode` 必须与 `--width/--height/--fps` 一致。
- `rikey` 为 32 位十六进制，`rikeyid` 为 31 位非负整数。
- 不重试、不写 Sunshine 状态、不重启服务。
- 启动参数只写 stdout，不落盘；由调用方负责保管。
- 响应缺少 `sessionUrl0` 时按启动失败处理，退出码 `2`。
