# updates/ 静态更新清单

本目录存放与最新 Release 附件**内容相同**的更新清单，作为 GitHub Releases API 不可达时的回退发现通道（客户端先查 API，失败后按 jsDelivr → raw 读取本目录文件）。首次发布 v1.2.2 前本目录可以只有本说明文件；从首个 Release 起每次发版同步更新。

| 文件 | 附件对应 | 生成方式 |
| --- | --- | --- |
| `ios-update.json` | Release `v*` 附件 `ios-update.json` | `python3 Tools/make_ios_update.py <ipa> --notes <md> --output updates/ios-update.json` |
| `android-update.json` | Release（`v*` 或 `android-v*`）附件 `update.json` | 复制该 Release 附件 `update.json` 的内容 |

## 发版同步步骤（2026-12-25 起双端独立发布，由 CI 自动完成）

1. iOS 在本仓库发版：bump `App/Info.plist` → commit → 打 `vX.Y.Z` tag 推送；Android 发版：bump `android/app/build.gradle.kts` → commit → 打 `android-vX.Y.Z` tag 推送（流程见 [RELEASE-PIPELINE.md](../docs/RELEASE-PIPELINE.md)）。两端可随时单独发，互不要求同版本。
2. `.github/workflows/release.yml` 的对应 publish job 会自动：生成本端清单 → 建该端 Release 并传资产（iOS 标 Latest；Android `--latest=false`）→ 服务端 digest 校验 → **只把本端清单 commit 进本目录并推送 main（`[skip ci]`，带 5 次 rebase 重试）** → purge 对应 jsDelivr 路径。iOS 发布只写 `ios-update.json`，Android 发布只写 `android-update.json`，并发发布互不覆盖。
3. 手工同步仅在 CI 清单入仓失败后兜底：把对应端的清单复制进本目录 commit + push。**不要手工改字段**：`version`/`build`/`size`/`sha256`/`releaseTag` 必须与 Release 附件和安装包一致，客户端会做全量校验，不一致直接报「版本信息无效」。

## 已知边界

- 静态清单只承载最新版本，App 内「版本记录」历史页仍依赖 Releases API。
- Android 静态清单缺少历史正文字段，回退路径下的 Release 正文为空，短说明（`notes`）正常显示。
- 镜像默认列表与覆盖方式见 UPDATE-PROTOCOL.md「国内镜像与静态清单」一节。
