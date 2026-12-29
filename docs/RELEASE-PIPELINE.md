# 发版流水线（本仓库 fork 版）

> **长期规则**：用户说「推送」并要求发版时，按本流程一次性完成。2026-12-22 起发布段全部由 CI（`.github/workflows/release.yml`）代劳，**本地不再下载 CI 产物**。
> **双端独立发布（2026-12-25 起）**：iOS 与 Android 各自发版、各自递增构建号，不要求同时或同版本号。

## 0. 前置条件（已核实可用）

| 项 | 状态 |
|---|---|
| GitHub 凭据 | `git credential fill`（host=github.com）取 token，scope 含 `repo, workflow`，可直接调 API |
| 发布流水线 | `.github/workflows/release.yml`：**push tag 触发单端发布**——iOS 打 `v*`（如 `v1.3.0`），Android 打 `android-v*`（如 `android-v1.3.0`）；`workflow_dispatch` 可选 `platform`（all/ios/android）干跑构建，不打 tag 不发布 |
| 编译检查 | 常规 push 仍走 `build-ios.yml`（macos-15）与 `build-android.yml`（路径过滤：iOS `App/**` 等、Android `android/**`） |
| 签名 | Android 用固定 keystore（GitHub Secrets `CARWITHIN_KEYSTORE_B64` / `CARWITHIN_KEYSTORE_PASSWORD`），release 构建约 3.4MB |
| 清单工具 | `Tools/make_ios_update.py` / `Tools/make_android_update.py` / `Tools/extract_changelog.py`（CI 内部调用，本地也可用；`extract_changelog.py` 支持 `--platform ios\|android`） |
| 本机限制 | Windows 无 Xcode/Android SDK，全部构建走 CI；本地只做提交、打 tag、API 验证 |

## 1. 版本决策

- iOS：读 `App/Info.plist`（CFBundleShortVersionString / CFBundleVersion），tag 为 `v$CFBundleShortVersionString`（如 `v1.3.0`）。
- Android：读 `android/app/build.gradle.kts`（versionName / versionCode / minSdk），tag 为 `android-v$versionName`（如 `android-v1.3.0`）。
- **两端构建号各自全局递增、互不比较、永不回退**；版本号可不动（如 `1.2.2 (33) → 1.2.2 (34)`）。跟随上游：合并后只 bump 本次要发的那一端，另一端保持原值。
- 首个 fork Release 的 build 必须 **> 30（iOS）/ > 13（Android）**，否则上游公开版用户收不到更新。
- **tag 与平台一一对应**：`v*` 只触发 iOS 发布，`android-v*` 只触发 Android 发布；CI 只校验 tag 与对应端版本号一致。
- **GitHub Latest 只给 iOS**：iOS Release 创建时带 `--latest`，Android Release 带 `--latest=false`。原因：iOS 客户端以 `/releases/latest` 为主发现通道，且要求该发布带唯一 `ios-update.json` 附件；Android Release 若抢占 Latest，iOS 检查更新会被打回静态清单。
- **CHANGELOG 分平台小节**：`## iOS 1.3.0（34）` / `## Android 1.3.0（24）`；CI 用 `extract_changelog.py --platform ios|android` 提取，两端同版本号也不会串节。旧的无平台或双端小节（如 `Fork v1.2.2（iOS 31 / Android 14）`）仍可作为通用回退。
- **静态清单各写各的**：iOS 发布只改 `updates/ios-update.json`，Android 发布只改 `updates/android-update.json`。
- **远程数据改动（车型库/预设/updates）不触发发版**；用户只说「推送」未说「发版」时，只提交推送、不打 tag。

## 2. 本地步骤（全程 5 分钟内）

```bash
TOKEN=$(printf "protocol=https\nhost=github.com\n\n" | git credential fill | grep "^password=" | cut -d= -f2)
REPO=zhangguirong/CarWithinDash
```

### A. 发 iOS

1. **bump iOS**：改 `App/Info.plist`（CFBundleShortVersionString / CFBundleVersion），CHANGELOG.md 顶部加 `## iOS X.Y.Z（build）` 小节；不动 Android。
2. **提交**：`git add App/Info.plist CHANGELOG.md && git commit`，然后 `git push origin main`（触发 `build-ios.yml` 编译检查）。
3. **打 tag 并推送**：`git tag vX.Y.Z <发版commit> && git push origin vX.Y.Z`。`release.yml` 只跑 `ios` + `publish-ios`。
4. **等待流水线**：`GET /repos/$REPO/actions/runs?per_page=5` 看 `Release CarWithin HUSKY`（iOS 约 10–35 分钟）。失败取 logs `GET .../runs/<id>/logs` 排障，**不要**手工补发。
5. **API 验证（零下载）**：
   ```bash
   curl -s -H "Authorization: Bearer $TOKEN" https://api.github.com/repos/$REPO/releases/latest
   ```
   - `tag_name == vX.Y.Z`（仍是 Latest），资产含 IPA 与 `ios-update.json` 两项；
   - 各资产 `digest`（GitHub 服务端 SHA-256）与 `updates/ios-update.json` 里 `sha256` 一致；
   - `https://cdn.jsdelivr.net/gh/$REPO@main/updates/ios-update.json` 已是新 build（CI 已 purge，最长延迟 12h）。
6. **产物归档（可选）**：从 Release 附件下载 IPA（可走 gh-proxy 加速）放入 `安装包/`，更新 `carwithin-150-300-delivery/改动说明.md`。

### B. 发 Android

1. **bump Android**：改 `android/app/build.gradle.kts`（versionCode / versionName），CHANGELOG.md 顶部加 `## Android X.Y.Z（code）` 小节；不动 iOS。
2. **提交**：`git add android/app/build.gradle.kts CHANGELOG.md && git commit`，然后 `git push origin main`（触发 `build-android.yml` 编译检查）。
3. **打 tag 并推送**：`git tag android-vX.Y.Z <发版commit> && git push origin android-vX.Y.Z`。`release.yml` 只跑 `android` + `publish-android`。
4. **等待流水线**：同上（Android 约 10–20 分钟）。
5. **API 验证**：
   ```bash
   curl -s -H "Authorization: Bearer $TOKEN" https://api.github.com/repos/$REPO/releases/tags/android-vX.Y.Z
   ```
   - 资产含 APK、`update.json`、`android-update.json`（不含 `ios-update.json`）；
   - 各资产 `digest` 与 `updates/android-update.json` 里 `sha256` 一致；
   - `GET /releases/latest` 仍指向 iOS 的 Release（未被 Android 抢占）；
   - jsDelivr `updates/android-update.json` 已是新 versionCode。
6. **产物归档（可选）**：同上，APK 放 `安装包/`。

## 3. CI 发布段做了什么（`publish-ios` / `publish-android`，勿手工重复）

共同步骤：下载对应端构建产物 → 校验 tag 与对应端版本一致 → `extract_changelog.py --platform …` 生成正文并生成清单 → `gh release create/upload --clobber` → 服务端 digest 与清单 sha256 强校验 → 只提交自己那份清单入 `updates/`（`[skip ci]`，带 5 次 rebase 重试）→ purge 自己的清单（iOS 还 purge 车型库清单）。

| 平台 | tag | Release 资产 | Latest | 清单入仓 |
| --- | --- | --- | --- | --- |
| iOS | `vX.Y.Z` | `CarWithin-HUSKY-unsigned.ipa`、`ios-update.json` | 是（`--latest`） | `updates/ios-update.json` |
| Android | `android-vX.Y.Z` | `CarWithin-HUSKY-release.apk`、`update.json`、`android-update.json` | 否（`--latest=false`） | `updates/android-update.json` |

## 4. 失败与回滚

- 构建 job（`ios` / `android`）失败：修代码 → 新 commit → 删旧 tag 重打（tag 指向新 commit）再推。
- `publish-*` 失败（digest 不符 / tag 与版本不符）：删掉**该平台**的 Release+tag 重来（`DELETE /repos/$REPO/releases/<id>`、`DELETE /repos/$REPO/git/refs/tags/<tag>`），**build 不复用已公开发布值**；只删对应端，不要动另一端的 Release。
- API 限流（匿名 60/h，认证 5000/h）：全部调用带 token 即可。
- **macOS job「刚好 15 分钟被 cancelled、无日志无 artifact」≠ 代码/超时配置问题**：GitHub 托管 macOS runner（尤其 arm64 池）容量不足时，排队拿不到 runner 的 job 会在约 15 分钟被平台直接取消。判定特征：`conclusion=cancelled`、`jobs` API 里 `runner_name` 为空 / `steps: []`、耗时 15:00~15:05、当前分支无并发 run、workflow 的 `timeout-minutes` 远大于 15。**处理：等或重跑（rerun-failed-jobs / 重新 dispatch）**，不要改代码；对比优秀 run（拿到 runner 时 build-ios 约 5 分钟）即可排除构建变慢。来源：GitHub Community #212075、DigiMonk73/BTCTX-MCP #1101。
- 清单入仓推送冲突：CI 内部已带 5 次 rebase 重试；仍失败时本地 `git pull --rebase` 后把对应 `dist/*.json` 复制进 `updates/` 提交。

## 5. 相关文档

- 更新协议与镜像回退：`UPDATE-PROTOCOL.md`
- updates/ 目录同步说明：`updates/README.md`
- CHANGELOG 小节提取：`Tools/extract_changelog.py`
