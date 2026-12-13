# 依赖升级配置（`dependabot.yml`）代码契约

> 文档状态：生效
> 目标代码文件：`.github/dependabot.yml`
> 所属产品能力：仓库维护
> 上位依据：《代码契约规则》与 [ITR-20261213-001](../../../iterations/ITR-20261213-001-GitHub工作流构建方案.md) 产品设计
> 适用范围：GitHub Actions 与 Gradle 依赖的自动升级 PR
> 下位产物：对应配置实现与 Dependabot 运行证据
> 变更依据：[`BIN-20261213-001-GitHub工作流构建方案.md`](../../../inputs/BIN-20261213-001-GitHub工作流构建方案.md) · 输入 001–008

## 文件定位

- 文件角色：Dependabot 版本更新配置。
- 所属组件：仓库维护。
- 核心对象：依赖生态、更新频率、分组与并发上限。
- 协作对象：`maintenance.yml`（依赖图）、`.github/workflows/*.yml`（被升级的 action 引用）。

## 作用

每周为 GitHub Actions 与 Gradle 依赖各开一批升级 PR，让工作流中的 SHA 固定引用和构建依赖保持可维护，同时限制并发 PR 数量，避免淹没评审队列。

## 职责边界

负责：
- `github-actions` 生态：每周检查，按 `actions/*`、`gradle/*` 分组。
- `gradle` 生态：每周检查，按运行时依赖与构建插件分组。
- 限制每个生态同时打开的 PR 数（5）。

不负责：
- 合并 PR；由人评审。
- 修改版本号策略或工作流逻辑。
- 处理 NDK、SDK 与 AGP 的大版本升级；这些由人手动评估。

## 外部操作

- `schedule(weekly) -> pull_request(ecosystem, group)`
- 分组规则：`group-name: actions-minor-patch`、`gradle-minor-patch` 等。

## 公共类型

- `ecosystem`：`github-actions`、`gradle`。
- `open-pull-requests-limit`：5，整数。

## 稳定错误

无。配置无效时 GitHub 在 Dependabot 页面报错，不影响其他工作流。

## 整体保证

- 只创建 PR，不直接推送默认分支。
- 同一生态同时打开的 PR 不超过 5 个。
- 升级 PR 必须经过 `ci.yml` 全部检查才可合并。

## 跨文件依赖

```yaml contract-dependencies
- target_source: .github/workflows/ci.yml
  target_contract: docs/new-paradigm/contracts/.github/workflows/ci.yml.md
  type: asynchronous-event
  required: true
  interaction: 升级 PR 触发校验，未通过不得合并
  failure: 校验失败时 PR 保持打开但不合并
```
