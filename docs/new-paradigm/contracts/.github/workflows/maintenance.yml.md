# 维护流水线（`maintenance.yml`）代码契约

> 文档状态：生效
> 目标代码文件：`.github/workflows/maintenance.yml`
> 所属产品能力：仓库维护
> 上位依据：《代码契约规则》与 [ITR-20261213-001](../../../iterations/ITR-20261213-001-GitHub工作流构建方案.md) 产品设计
> 适用范围：默认分支的依赖图提交与 issue/PR 过期清理；不涉及构建与发布
> 下位产物：对应工作流实现与 Actions 运行证据
> 变更依据：[`BIN-20261213-001-GitHub工作流构建方案.md`](../../../inputs/BIN-20261213-001-GitHub工作流构建方案.md) · 输入 001–008

## 文件定位

- 文件角色：GitHub Actions 维护工作流定义。
- 所属组件：仓库维护。
- 核心对象：Gradle 依赖图、issue 与 PR 的过期状态。
- 协作对象：`.github/dependabot.yml`（消费依赖图产生升级 PR）；GitHub 仓库设置中的 Dependabot alerts。

## 作用

在默认分支推送与每周定时时，把 Gradle 依赖图提交给 GitHub 供 Dependabot 告警，并按固定阈值标记与关闭长时间无活动的 issue/PR，替代原 ProBot 配置。

## 职责边界

负责：
- `push` 到 `master` 时提交依赖图（需要 `contents: write`）。
- 每周一定时清理：90 天无活动标记 `stale`，再 7 天关闭；豁免 `accepted`、`bug`、`enhancement`、`meta`。
- 提供 `workflow_dispatch` 手动触发。

不负责：
- 构建、测试与发布。
- 依赖升级 PR 的创建；由 Dependabot 负责。
- 修改 issue/PR 正文或标签之外的仓库内容。

## 外部操作

- `on(push[master] | schedule["0 3 * * 1"] | workflow_dispatch) -> run`
- `job dependency-submission -> dependency graph update`
- `job stale -> issue/PR state change`：标记、评论与关闭。

## 公共类型

- `stale-days`：90，整数天。
- `close-days`：7，标记后关闭的等待天数。
- `exempt-labels`：`accepted`、`bug`、`enhancement`、`meta`。

## 稳定错误

- 依赖图提交失败：job 失败，不影响构建与发布。
- 权限不足：job 失败并在日志给出缺失权限。

## 整体保证

- 不触碰构建产物、tag 与 Release。
- 清理阈值与豁免标签固定，不随运行变化。
- 仅使用 `contents: write`、`issues: write`、`pull-requests: write` 的最小集合。

## 跨文件依赖

```yaml contract-dependencies
- target_source: .github/dependabot.yml
  target_contract: docs/new-paradigm/contracts/.github/dependabot.yml.md
  type: asynchronous-event
  required: false
  interaction: 依赖图提交后供 Dependabot 生成升级 PR
  failure: 依赖图缺失时 Dependabot 只能按锁文件与清单工作
```
