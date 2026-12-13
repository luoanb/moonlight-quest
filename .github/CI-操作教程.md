# CI 与发布操作教程

> 性质：非规范性操作指南，不参与治理裁决；产品语义以 `docs/new-paradigm/` 为准。
> 适用仓库：`luoanb/moonlight-quest`
> 对应流水线：`.github/workflows/ci.yml`、`release.yml`、`maintenance.yml`、`.github/dependabot.yml`

本教程覆盖仓库 Owner 需要亲手完成的一次性配置、每次发版的操作，以及常见故障处理。

## 一、一次性配置

### 1.1 生成并配置发布密钥

签名密钥不入库，只以 Secrets 形式存在。首次发布前执行：

```bash
keytool -genkeypair -v -keystore release.keystore -storetype PKCS12 \
  -alias moonlight -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Moonlight Quest, O=MoonlightQuest, C=CN"

base64 -w0 release.keystore > release.keystore.b64   # macOS 用 base64 -i

gh secret set KEYSTORE_BASE64 --repo luoanb/moonlight-quest < release.keystore.b64
gh secret set KEYSTORE_PASSWORD --repo luoanb/moonlight-quest
gh secret set KEY_ALIAS --repo luoanb/moonlight-quest        # 即 moonlight
gh secret set KEY_PASSWORD --repo luoanb/moonlight-quest
```

**务必离线备份 `release.keystore` 与密码**：签名更换后，已安装用户无法覆盖升级。

### 1.2 给 `release` 环境加人工审批

发布必须经人工批准，避免误触发 tag 直接出包。

网页：Settings → Environments → New environment → 名称 `release` → Required reviewers 勾选自己 → Save。

命令行等价：

```bash
gh api user --jq .id    # 取自己的数字 ID
gh api -X PUT repos/luoanb/moonlight-quest/environments/release \
  -H "Accept: application/vnd.github+json" \
  -f "reviewers[][type]=User" -F "reviewers[][id]=<上一步的 ID>"
```

### 1.3 设置 `master` 分支保护

网页：Settings → Branches → Add branch ruleset → 目标 `master` → Require status checks，勾选：

- `lint`
- `test`
- `assemble (nonRoot)`
- `assemble (root)`

命令行等价（需 admin 权限）：

```bash
gh api -X PUT repos/luoanb/moonlight-quest/branches/master/protection \
  -H "Accept: application/vnd.github+json" \
  --input - <<'JSON'
{
  "required_status_checks": {
    "strict": true,
    "contexts": ["lint", "test", "assemble (nonRoot)", "assemble (root)"]
  },
  "enforce_admins": false,
  "required_pull_request_reviews": null,
  "restrictions": null
}
JSON
```

## 二、发一个正式版

```bash
git tag v12.3.0
git push origin v12.3.0
```

1. Actions 中 `release` 运行停在 `release` 环境，等待审批；
2. 点 **Review deployments → Approve**；
3. 构建产出签名 nonRoot APK、AAB、root APK、mapping、native symbols、`SHA256SUMS`；
4. GitHub Release 自动创建，版本说明取 `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`，缺失时退回占位文本。

版本规则：`versionName` = tag 去掉 `v`（`v12.3.0` → `12.3.0`）；`versionCode = 1000 + run_number`，单调递增。

### 发布后验收

```bash
gh release view v12.3.0 --repo luoanb/moonlight-quest
sha256sum -c SHA256SUMS
apksigner verify --print-certs app-nonRoot-release.apk
```

## 三、日常操作

| 场景 | 操作 |
|---|---|
| 开 PR | 自动跑 `ci`，结果作为 PR 检查；不产出可安装包 |
| 改工作流 | 推分支触发 `ci` 自检，合并前看 PR 检查 |
| 手动重发某 tag | Actions → release → Run workflow，填 tag |
| 依赖升级 | Dependabot 每周开 PR，过 `ci` 后合并 |
| issue 过期清理 | `maintenance` 每周一自动执行，90 天标记 + 7 天关闭 |

## 四、故障处理

| 现象 | 原因与处理 |
|---|---|
| `ci` 报 429 / Too Many Requests | Maven Central 限流；Actions 页面 Re-run failed jobs |
| PR 产物装不上 | 预期行为：CI 只产 unsigned 包 |
| 发布卡住不动 | `release` 环境等审批；到 Actions 页面 Approve |
| 发布失败在签名 | 检查四个 Secrets 是否齐全、base64 是否完整 |
| AAB 上传 Play 被拒 | root 变体 `maxSdk 25` 不能上架；只上传 nonRoot AAB |
| tag 推送但没触发 | tag 需匹配 `v*.*.*`，且由有权限的账号推送 |
| 需要构建 debug | 明确不支持：流水线只构建 release |

## 五、回滚

- **撤销一次误发**：删除对应 GitHub Release 与 tag（`git push --delete origin <tag>`），修好后发更高版本号，不要复用已发布的 `versionCode`。
- **撤销工作流改动**：revert 对应提交；`ci` 与 `release` 分开回滚不影响对方。

## 六、设计边界（避免误改）

- 不产出 debug 安装包；单测例外地运行在 `nonRootDebug`（AGP 9 不生成 release 单测任务）。
- root 变体只出 APK，不上 Play。
- 所有 action 固定到 commit SHA，升级走 Dependabot PR。
- 密钥只经 Secrets 与 `MOONLIGHT_*` 环境变量进入构建，不写入仓库或日志。
