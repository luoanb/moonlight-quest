# 发布流水线（`release.yml`）代码契约

> 文档状态：生效
> 目标代码文件：`.github/workflows/release.yml`
> 所属产品能力：发布交付
> 上位依据：《代码契约规则》与 [ITR-20261213-001](../../../iterations/ITR-20261213-001-GitHub工作流构建方案.md) 产品设计
> 适用范围：`v*` tag 与手动触发的正式发布；不覆盖 PR 校验
> 下位产物：对应工作流实现、GitHub Release 与 Actions 运行证据
> 变更依据：[`BIN-20261213-001-GitHub工作流构建方案.md`](../../../inputs/BIN-20261213-001-GitHub工作流构建方案.md) · 输入 001–008

## 文件定位

- 文件角色：GitHub Actions 发布工作流定义。
- 所属组件：仓库发布交付。
- 核心对象：tag、发布环境审批、签名密钥、APK/AAB、校验和与来源证明。
- 协作对象：`app/build.gradle`（版本号注入与签名配置）；`fastlane/metadata`（发布说明来源）。

## 作用

在打 `v*` tag 或手动触发时，先停在受保护的 `release` 环境等待人工审批；批准后构建并签名 `nonRoot` 的 APK 与 AAB、`root` 的 APK，校验签名与校验和，附上 mapping、native symbols 与来源证明，发布为 GitHub Release。

## 职责边界

负责：
- 声明 `push` tag `v*.*.*` 与 `workflow_dispatch`（可指定 tag）触发。
- 在 `release` 环境上要求人工审批，未批准前不执行构建。
- 从 tag 推导 `versionName`，以 `1000 + run_number` 生成 `versionCode` 并传给 Gradle。
- 解码 keystore 到 `$RUNNER_TEMP`，注入签名环境变量，任务结束后删除。
- 产出并上传：nonRoot APK、nonRoot AAB、root APK、`mapping.txt`、native symbols、`SHA256SUMS`。
- 用 `apksigner verify` 校验签名，用 `sha256sum -c` 校验附件，生成构建来源证明。
- 创建或更新同名 GitHub Release，发布说明取 `fastlane/metadata/android/*/changelogs/<versionCode>.txt`。

不负责：
- 触发 PR 校验；由 `ci.yml` 负责。
- Play 上传；当前不接入（产品设计第 2 项）。
- 生成或保管 keystore；密钥只经 secret 注入。
- 版本号策略之外的构建语义；由 `app/build.gradle` 定义。

## 外部操作

- `on(push tag "v*.*.*" | workflow_dispatch[tag]) -> run`
- `job build[environment=release] -> artifacts`：未获审批时停在等待状态，不消耗构建时间。
- `job publish -> release`：上传附件并返回 Release URL。
- Secret 输入：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`。

## 公共类型

- `versionName`：tag 去掉前缀 `v` 的字符串，如 `v12.3.0` → `12.3.0`。
- `versionCode`：整数，`1000 + github.run_number`。
- `artifact`：`apk-nonroot`、`aab-nonroot`、`apk-root`、`mapping`、`symbols`、`checksums`。

## 稳定错误

- 未提供任一签名 secret：构建失败，不产出未签名发布物。
- `apksigner verify` 失败：发布 job 失败，Release 不创建。
- 校验和不匹配：发布 job 失败，已上传附件保留供排查。
- tag 不是 `vX.Y.Z`：`versionName` 推导失败，运行终止。
- 发布说明文件缺失：Release 正文留空并告警，不阻断发布。

## 整体保证

- 审批通过前不执行任何构建或上传。
- 同一 tag 重跑：`versionCode` 一致，Release 原地覆盖，不产生重复版本。
- 发布附件只含已签名、已校验的产物；`.idsig` 与临时 keystore 不入 Release。
- 签名密钥只在本工作流内使用，PR 与 fork 无法读取。
- 所有 action 固定到完整 commit SHA。

## 跨文件依赖

```yaml contract-dependencies
- target_source: app/build.gradle
  target_contract: docs/new-paradigm/contracts/app/build.gradle.md
  type: data-reference
  required: true
  interaction: 传入 versionCode/versionName 与签名环境变量，取得已签名 APK/AAB 与 mapping
  failure: 注入属性缺失时回退缺省版本，发布件版本与 tag 不一致即视为失败
```
