# 发版流水线（本仓库 fork 版）

> **长期规则**：用户说「推送」并要求发版时，按本流程一次性完成。2026-12-22 起发布段全部由 CI（`.github/workflows/release.yml`）代劳，**本地不再下载 CI 产物**。

## 0. 前置条件（已核实可用）

| 项 | 状态 |
|---|---|
| GitHub 凭据 | `git credential fill`（host=github.com）取 token，scope 含 `repo, workflow`，可直接调 API |
| 发布流水线 | `.github/workflows/release.yml`：**push `v*` tag 触发**，双端并行构建 → 生成清单 → 建 Release 传 4 资产 → 服务端 digest 校验 → 清单入仓 → 刷新 jsDelivr |
| 编译检查 | 常规 push 仍走 `build-ios.yml`（macos-15）与 `build-android.yml`（路径过滤：iOS `App/**` 等、Android `android/**`） |
| 签名 | Android 用固定 keystore（GitHub Secrets `CARWITHIN_KEYSTORE_B64` / `CARWITHIN_KEYSTORE_PASSWORD`），release 构建约 3.4MB |
| 清单工具 | `Tools/make_ios_update.py` / `Tools/make_android_update.py` / `Tools/extract_changelog.py`（CI 内部调用，本地也可用） |
| 本机限制 | Windows 无 Xcode/Android SDK，全部构建走 CI；本地只做提交、打 tag、API 验证 |

## 1. 版本决策

- 读当前值：iOS `App/Info.plist`（CFBundleShortVersionString / CFBundleVersion）、Android `android/app/build.gradle.kts`（versionName / versionCode / minSdk）。
- 规则（详见 UPDATE-PROTOCOL.md）：**build 全局递增，永不回退**。跟随上游：上游发更高 build → 合并 → 本仓库发对应版；上游版间发修复版 → 当前值 +1。版本号可不动（如 `1.2.2 (30) → 1.2.2 (31)`）。
- 首个 fork Release 的 build 必须 **> 30（iOS）/ > 13（Android）**，否则上游公开版用户收不到更新。
- 发版前 bump：改 Info.plist 与 build.gradle.kts → 本次发版 commit 一并包含，并补 CHANGELOG.md（CI 从中自动提取发布正文与清单 notes）。
- **单 tag 双端**：tag 必须等于 `v$versionName` 且两端版本号一致（CI 会校验，不一致直接失败）。
- **远程数据改动（车型库/预设/updates）不触发发版**；用户只说「推送」未说「发版」时，只提交推送、不打 tag。

## 2. 本地步骤（全程 5 分钟内）

```bash
TOKEN=$(printf "protocol=https\nhost=github.com\n\n" | git credential fill | grep "^password=" | cut -d= -f2)
REPO=zhangguirong/CarWithinDash
```

1. **bump 版本**：改 `App/Info.plist`（CFBundleVersion +1）与 `android/app/build.gradle.kts`（versionCode +1，versionName 与 iOS 对齐）；CHANGELOG.md 顶部加该版本小节（`## vX.Y.Z …` 或含版本号的标题）。
2. **提交**：`git add … && git commit`，然后 `git push origin main`。
3. **打 tag 并推送**：`git tag vX.Y.Z <发版commit> && git push origin vX.Y.Z`。push tag 自动触发 `release.yml`。
4. **等待流水线**：`GET /repos/$REPO/actions/runs?per_page=5` 看 `Release CarWithin HUSKY`（约 20–35 分钟）。三 job：`android` / `ios` 并行 → `publish`；任一失败取 logs `GET .../runs/<id>/logs` 排障，**不要**手工补发。
5. **API 验证（零下载）**：
   ```bash
   curl -s -H "Authorization: Bearer $TOKEN" https://api.github.com/repos/$REPO/releases/latest
   ```
   - `tag_name` 正确、4 资产齐全；
   - 每个资产的 `digest`（GitHub 服务端计算的 SHA-256）与 `updates/*.json` 里 `sha256` 逐一比对；
   - `https://cdn.jsdelivr.net/gh/$REPO@main/updates/ios-update.json` 已是新 build（CI 已 purge，最长延迟 12h）。
   - 手机端实测（可选）：装旧 build → 关于/设置 → 检查更新 → 弹卡、下载、校验
6. **产物归档（可选）**：直接从 Release 附件下载（可走 gh-proxy 加速）：
   `https://gh-proxy.com/https://github.com/$REPO/releases/download/vX.Y.Z/<资产名>`，放入 `安装包/`；更新 `carwithin-150-300-delivery/改动说明.md`。

## 3. CI 发布段做了什么（publish job，勿手工重复）

1. 下载双端构建产物（GitHub 内网，快）。
2. 校验 tag == Android versionName == iOS CFBundleShortVersionString。
3. `Tools/extract_changelog.py` 从 CHANGELOG.md 提取发布正文；两个 make_* 工具生成清单。
4. `gh release create/upload --clobber` 传 4 资产（IPA / APK / 两份 JSON）。
5. **服务端 digest 与清单 sha256 强校验**（不一致即 fail，杜绝传错包）。
6. 清单 commit 进 `updates/`（`[skip ci]`，带 5 次 rebase 重试）。
7. purge jsDelivr 并回读确认。

## 4. 失败与回滚

- 构建 job（android/ios）失败：修代码 → 新 commit → 删旧 tag 重打（tag 指向新 commit）再推。
- `publish` 失败（digest 不符 / tag 与版本不符）：**Release 可能已带错资产**——删掉整个 Release+tag 重来（`DELETE /repos/$REPO/releases/<id>`、`DELETE /repos/$REPO/git/refs/tags/<tag>`），**build 不复用已公开发布值**。
- API 限流（匿名 60/h，认证 5000/h）：全部调用带 token 即可。
- 清单入仓推送冲突：CI 内部已带 5 次 rebase 重试；仍失败时本地手工 `git pull --rebase` 后把 `dist/*.json` 复制进 `updates/` 提交。

## 5. 相关文档

- 更新协议与镜像回退：`UPDATE-PROTOCOL.md`
- updates/ 目录同步说明：`updates/README.md`
- CHANGELOG 小节提取：`Tools/extract_changelog.py`
