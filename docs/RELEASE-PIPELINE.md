# 发版流水线（本仓库 fork 版）

> **长期规则**：用户说「推送」并要求发版时，按本流程一次性完成：提交 → 云端打包 → 生成清单 → 建 Release 传资产 → 静态清单入仓 → 验证。本文档供任何会话照做，无需再问。

## 0. 前置条件（已核实可用）

| 项 | 状态 |
|---|---|
| GitHub 凭据 | `git credential fill`（host=github.com）取 token，scope 含 `repo, workflow`，可直接调 API |
| CI 打包 | `.github/workflows/build-ios.yml`（macos-15，未签名 IPA）与 `build-android.yml`（APK），push main 或 workflow_dispatch 触发 |
| CI 产物 | artifact 名 `CarWithin-HUSKY-unsigned-ipa` / `CarWithin-HUSKY-debug-apk`，保留 30 天 |
| iOS 清单 | `python3 Tools/make_ios_update.py <ipa> --notes <文件> --output ios-update.json`（自动提取 build/size/SHA-256） |
| Android 清单 | `python3 Tools/make_android_update.py <apk> --notes "..." --output update.json`（版本默认读 build.gradle.kts） |
| 本机限制 | Windows 无 Xcode/Android SDK，**iOS/Android 包都必须走 CI**，本地只生成清单与调 API |

## 1. 版本决策

- 读当前值：iOS `App/Info.plist`（CFBundleShortVersionString / CFBundleVersion）、Android `android/app/build.gradle.kts`（versionName / versionCode / minSdk）。
- 规则（详见 UPDATE-PROTOCOL.md）：**build 全局递增，永不回退**。跟随上游：上游发更高 build → 合并 → 本仓库发对应版；上游版间发修复版 → 当前值 +1。版本号可不动（如 `1.2.2 (30) → 1.2.2 (31)`）。
- 首个 fork Release 的 build 必须 **> 30（iOS）/ > 13（Android）**，否则上游公开版用户收不到更新。
- 发版前 bump：改 Info.plist 与 build.gradle.kts → 本次发版 commit 一并包含。
- **远程数据改动（车型库/预设/updates）不触发发版**；用户只说「推送」未说「发版」时，只提交推送、不建 Release。

## 2. 执行步骤（按序，全程 token 走 API）

```bash
TOKEN=$(printf "protocol=https\nhost=github.com\n\n" | git credential fill | grep "^password=" | cut -d= -f2)
REPO=zhangguirong/CarWithinDash
```

1. **提交并推送 main**：`git add <改动> && git commit && git push origin main`。push 自动触发两个 build workflow。
2. **等待 CI**：轮询 `GET /repos/$REPO/actions/runs?branch=main&per_page=5`，等两个 `conclusion: success`（约 15–30 分钟）。失败则取日志 `GET .../runs/<id>/logs` 排障，**不要**发布。
3. **下载产物**：`GET .../actions/runs/<id>/artifacts` → 下载 zip → 解压得 `CarWithin-HUSKY-unsigned.ipa` / `CarWithin-HUSKY-debug.apk`。
4. **生成清单**：
   ```bash
   python3 Tools/make_ios_update.py CarWithin-1.2.2-unsigned.ipa --notes notes.txt --output ios-update.json
   python3 Tools/make_android_update.py CarWithin-HUSKY-debug.apk --notes "..." --output update.json
   ```
   notes 用本次变更摘要（中文）；tag 约定：**单 tag 双端发布**（`vX.Y.Z` 同时挂 IPA+APK+两份清单），iOS 清单 releaseTag=`v版本`，Android releaseTag=`v版本`（静态通道校验 tag==`v$versionName`）。
5. **建 Release 并上传 4 个资产**：
   ```bash
   curl -X POST -H "Authorization: Bearer $TOKEN" https://api.github.com/repos/$REPO/releases \
     -d '{"tag_name":"v1.2.2","target_commitish":"main","name":"v1.2.2","body":"<Release 正文 markdown>","draft":false,"prerelease":false}'
   # 上传资产（每个文件一次，Content-Type: application/octet-stream）
   curl -X POST -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/octet-stream" \
     --data-binary @<文件> "https://uploads.github.com/repos/$REPO/releases/<id>/assets?name=<文件名>"
   ```
   必须非草稿、非预发布（App 只认 latest 正式版）；文件名与清单字段一致。
6. **静态清单入仓**：把两份 JSON 复制进 `updates/`，commit + push。
7. **验证（全部通过才算完成）**：
   - `GET /repos/$REPO/releases/latest` → tag、资产齐全
   - iOS 清单三对齐：JSON 的 tag/ipaName/size/sha256 == Release 附件实际值
   - `https://cdn.jsdelivr.net/gh/$REPO@main/updates/ios-update.json` 内容为新版；**若为旧版，先 purge**：`curl https://purge.jsdelivr.net/gh/$REPO@main/updates/ios-update.json`（android 同理）。jsDelivr 分支缓存最长 12h，purge 不生效时告知用户静候
   - 手机端实测（可选）：装旧 build → 关于/设置 → 检查更新 → 弹卡、下载、校验

## 3. 失败与回滚

- CI 红：不发布，修复后重跑（同轮重打包不重复递增 build）。
- Release 发错（资产不全/校验不过）：删掉整个 Release+tag 重来（`DELETE /repos/$REPO/releases/<id>`、`DELETE /repos/$REPO/git/refs/tags/<tag>`），**build 不复用已公开发布值**；未公开的草稿可随意重试。
- API 限流（匿名 60/h，认证 5000/h）：全部调用带 token 即可。

## 4. 相关文档

- 更新协议与镜像回退：`UPDATE-PROTOCOL.md`
- updates/ 目录同步说明：`updates/README.md`
- iOS 清单字段细节：`Tools/make_ios_update.py` 注释与 UPDATE-PROTOCOL.md「JSON 与文件校验」
