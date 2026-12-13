# 持续集成校验流水线（`ci.yml`）代码契约

> 文档状态：生效
> 目标代码文件：`.github/workflows/ci.yml`
> 所属产品能力：构建校验
> 上位依据：《代码契约规则》与 [ITR-20261213-001](../../../iterations/ITR-20261213-001-GitHub工作流构建方案.md) 产品设计
> 适用范围：PR、默认分支推送与合并队列上的 release 变体校验；不涉及签名、发布与 Play 上传
> 下位产物：对应工作流实现与 Actions 运行证据
> 变更依据：[`BIN-20261213-001-GitHub工作流构建方案.md`](../../../inputs/BIN-20261213-001-GitHub工作流构建方案.md) · 输入 001–008

## 文件定位

- 文件角色：GitHub Actions 校验工作流定义。
- 所属组件：仓库持续集成。
- 核心对象：workflow 触发事件、作业、检查结果与诊断产物。
- 协作对象：`app/build.gradle`（提供变体、任务与版本号语义）；发布由 `release.yml` 独立承担。

## 作用

在 PR、默认分支推送与合并队列上，用固定的 Linux 环境编译两个 release 变体、运行单元测试与 lint，把结果作为 PR 检查暴露，并留下可下载的诊断产物；它不产出可安装的发布包。

## 职责边界

负责：
- 声明 `pull_request`、`push` 到 `master`、`merge_group` 触发。
- 提供三个检查：`lint`（`lintNonRootRelease`，上传 SARIF）、`test`（`testNonRootDebugUnitTest`，AGP 9 不生成 release 单测任务）、`assemble`（`nonRoot` 与 `root` 的 unsigned release 产物）。
- 同一 ref 只保留一个运行，新运行取消旧运行；单任务超时 30 分钟。
- 失败时上传测试报告、lint 报告与构建日志。

不负责：
- 签名、GitHub Release、Play 上传；这些属于 `release.yml`。
- debug 安装包：不产出、不上传 `Debug` 变体 APK；单测例外地运行在 `nonRootDebug` 上，因为 AGP 9 只为 debug 变体生成单测任务。
- 版本号与签名配置的推导规则；这些由 `app/build.gradle` 定义。

## 外部操作

- `on(pull_request | push[master] | merge_group) -> run`
- `job lint -> check "ci / lint"`：lint 报 error 时失败，warning 不导致失败。
- `job test -> check "ci / test"`：任一单测失败即失败。
- `job assemble(flavor: nonRoot | root) -> unsigned release APK`
- 产物 `test-reports`、`lint-sarif`、`unsigned-apk`：运行结束后可下载。

## 公共类型

- `check`：GitHub 检查名，形如 `ci / <job>`，供分支保护引用。
- `flavor`：`nonRoot`、`root`，必须与 `app/build.gradle` 的 productFlavors 同名。

## 稳定错误

- 编译失败：对应 job 失败，检查标红；启用分支保护时阻断合并。
- 单测失败：`ci / test` 失败，报告作为 artifact 上传。
- lint 出现 error：`ci / lint` 失败并上传 SARIF。
- 子模块未检出：`assemble` 在 native 编译阶段失败。

## 整体保证

- 不引用任何 secret；fork PR 与同仓 PR 行为一致。
- 不产出已签名包：产物执行 `apksigner verify` 必须失败。
- 所有 action 固定到完整 commit SHA。
- Gradle 缓存只由默认分支写入，PR 只读。
- 版本号缺省取 `app/build.gradle` 的回退值，不注入 tag。

## 跨文件依赖

```yaml contract-dependencies
- target_source: app/build.gradle
  target_contract: docs/new-paradigm/contracts/app/build.gradle.md
  type: data-reference
  required: true
  interaction: 使用 flavor 名、release 任务名与版本号缺省语义
  failure: 变体或任务改名后 assemble/test 立即失败
```
