# CarWithin iOS 更新协议

> **本仓库发布通道（fork，2026-12-21 起）**：检查更新与安装包下载均指向 `zhangguirong/CarWithinDash` 的 GitHub Releases（iOS 见 `App/AppReleaseService.swift` 的 `repoSlug`，Android 见 `AndroidUpdates.kt` 的 `REPO`，冒烟 stub 见 `Tools/UpdateSmoke.swift`）。合并上游 `xmz28/CarWithin` 时：上述三处与本节保留 fork 侧取值，上游其余改动正常接受；`repoSlug`/`REPO` 若出现冲突，以 fork 侧为准。
>
> **双端独立发布（2026-12-25 起）**：iOS 与 Android 分别发版，不要求同时或同版本号，构建号按端各自全局递增、互不比较。iOS 发布用 `vX.Y.Z` 标签（已装客户端只识别 `v` 开头的数字标签）；Android 发布用 `android-vX.Y.Z` 标签（Android 客户端 `AndroidUpdates.kt` 按此前缀识别并排除 iOS 发布）。**GitHub Latest 只标记 iOS Release**：Android Release 创建时必须 `--latest=false`，否则 iOS 客户端以 `/releases/latest` 为主发现通道时会拿到不含 `ios-update.json` 的 Android 发布并报错/退回静态清单。两端的静态清单各写各的：iOS 只更新 `updates/ios-update.json`，Android 只更新 `updates/android-update.json`。
>
> 版本号与构建号的取值：只 bump 本次要发布的那一端；基线为上游公开版 iOS 1.2.2（30）、Android 1.2.1（13）。**仅代码小修复时版本号不变、构建号 +1**（如 `1.2.2 (34)`）——构建号仍是客户端唯一的比较键，相同构建号重传新代码对已装用户不可见；远程数据（车型库、车型预设）与文档不需要发版。构建号永不回退；合并上游后再发版时取大于本端历史发布值的构建号。从上游公开版切换到本通道的设备，需等待本仓库 Release 的 build 大于其已装版本才会收到更新提示。CHANGELOG 按平台分节（`## iOS X.Y.Z（build）` / `## Android X.Y.Z（code）`），CI 用 `extract_changelog.py --platform` 提取对应小节。

## 国内镜像与静态清单（2026-12-21）

国内直连 GitHub 时好时坏，客户端按层回退；**内容校验（大小 + SHA-256 + 包名/签名）与下载来源无关**，镜像被篡改会被校验拦下：

| 层 | 顺序 | 实现 |
| --- | --- | --- |
| 更新发现（iOS） | Releases API → jsDelivr 静态清单 → raw 静态清单 | `AppReleaseService.latest()` 回退 `staticLatest()` |
| 更新发现（Android） | Releases API → jsDelivr / raw 静态清单 | `AndroidUpdates.inspect()` 回退 `staticUpdate()` |
| 清单/附件读取（Android） | 直连 → `gh-proxy.com` → `gh-proxy.net` | `AndroidUpdates.read()`，API 域名不加前缀 |
| IPA 下载（iOS） | 直连 → 镜像前缀依次尝试 | `ReleaseDownload` 多候选，前缀可用 UserDefaults `releaseMirrorPrefixes`（逗号分隔，仅 https）覆盖默认列表 |
| APK 下载（Android） | 直连 → 镜像前缀依次尝试 | `AndroidUpdateInstaller.download` |

静态清单是仓库 main 分支上的 `updates/ios-update.json` 与 `updates/android-update.json`，与对应 Release 附件内容相同（同 schema）；它们只提供最新版本（历史记录仍走 Releases API）。**发布流程新增一步**：附件上传 Release 后，把同一份 JSON 提交进仓库 `updates/` 目录（生成方式见 `updates/README.md`）。客户端无法区分镜像与直链的可用性差异时按顺序尝试，全部失败才报错；默认镜像列表是公共免费服务，可能限速或失效，必要时更新客户端常量或让用户设置覆盖值。

本协议于开发版 1.0.1（12）接入，已随正式版 1.0.1（13）发布，并提供配套 ios-update.json。日常开发保持应用版本号和构建号不变。准备正式发布时，未指定版本则末位版本号与构建号各加 1；用户指定版本号时按要求设置，构建号仍保持全局递增。先更新本地 `App/Info.plist`，再从同一份源码打包并生成清单。同一轮发布重打包或重试上传不重复递增；已公开的版本不覆盖、不回退。详细规则见 [AGENTS.md](AGENTS.md)。

## 发现与比较

读取 `https://api.github.com/repos/zhangguirong/CarWithinDash/releases/latest`，再下载该正式发布中的 `ios-update.json`。每次实际检查都会读取 JSON，即使本机已是最新版。自动检查沿用前台空闲、成功后间隔 24 小时、失败 15 分钟后再试的策略。

只比较 JSON 的整数 `build` 与本机 `CFBundleVersion`；远端更大才自动提示。`version` 用于展示，并须与 Release 的数字标签一致。忽略按构建号记录。所有公开构建号必须全局递增，不重复、不归零；旧分支补发也必须由发布者确认不会把用户引向更旧的产品版本。

不以运行时 Bundle ID 作为更新身份，避免合法自签改 Bundle ID 后无法检查。产品固定为 `CarWithin`，平台固定为 `ios`。

## JSON 与文件校验

附件名称为 `ios-update.json`，UTF-8，最大 128 KiB。字段：`schemaVersion`（1）、`product`、`platform`、`version`、`build`、`minimumOSVersion`、`releaseTag`、`ipaName`、`size`、`sha256`、`notes`。

`notes` 保存简短更新说明。App 默认显示该说明，完整 Release 正文通过展开入口查看。JSON 中的标签、IPA 文件名、大小、SHA-256 与 Release 附件必须一致。下载包沿用文件格式、大小和 SHA-256 校验；最低系统不满足时显示要求并禁用该版本下载入口。

最新版本缺少或包含无效 JSON 时明确报错，不回退到仅比较版本号。历史记录仍可浏览没有 JSON 的旧发布及其原始说明，不据此判定当前是否有更新。

## 生成与发布

从最终对外发布的 IPA 生成，避免手填构建号和哈希：

```sh
python3 Tools/make_ios_update.py /absolute/path/CarWithin-1.0.1-unsigned.ipa \
  --notes /absolute/path/update-notes.md --output /absolute/path/ios-update.json
```

审核后将 IPA 与 JSON 上传到同一个正式 Release，并设置 Latest。发布新版本时使用数字标签，例如 `v1.0.1`，保留 IPA 和 Release 正文，让只识别版本号的旧客户端仍能发现升级。首次迁移版本必须高于公开的 1.0.0，仅递增构建号不足以触发旧客户端更新。

## 检查次数

开发者查看该 JSON 附件的 GitHub `download_count`，作为各版本清单请求量的近似参考。它不是精确检查成功次数或独立用户数：人工下载、重试、缓存、网络失败、计数延迟和测试都会影响结果；在请求 JSON 前失败的检查不会计入。各 Release 的清单分别计数，跨版本汇总需相加。删除并重新上传附件可能重置计数。客户端不包含 GitHub 管理令牌，不上传设备标识。

## 当前线上边界

2026-11-18 经用户授权，已向公开 Latest v1.0.0（11）补上传 ios-update.json。按原 IPA 核对最低 iOS 16.4、大小 1,789,882 字节及 SHA-256；通过当前解析器、下载校验和构建 12 不提示降级的检查。上传后回读一致，原 IPA、正文、标签、发布日期及 Latest 未变。v0.2 暂未补充。

用户确认历史详情继续显示 Release Markdown，不接入逐条 JSON 详情读取。此方案作为后续跨项目版本记录文案的默认值；Ninebot Pro iOS 当前先显示 JSON notes、展开显示完整 Markdown，保留现状，不因规范更新立即迁移。减少的是文案展示的额外网络请求，更新发现与安装包校验仍按各项目协议执行。当前版本检查页面仍按现有实现优先显示 JSON notes，历史页面显示正文，两者不混同。本轮未修改应用代码。CarWithin 与 Ninebot Pro iOS 的检查和 App 内版本记录均排除草稿、预发布；GitHub 网页仍可访问它们。

## 本地回归检查

```sh
xcrun swiftc -parse-as-library App/AppReleaseService.swift Tools/UpdateSmoke.swift -o /tmp/carwithin-update-smoke
/tmp/carwithin-update-smoke
```

覆盖 JSON 发现、产品和附件一致性、仅构建号排序、按构建忽略、检查间隔、缺失清单，以及浏览历史不读取统计清单。使用模拟响应，不修改线上发布。

## 英文更新说明（2026-11-24）

清单新增可选字符串 `notesEn`，`schemaVersion` 继续为 1。`notes` 仍为非空中文说明，旧客户端忽略新增字段。新版 App 根据当前 App 语言选择说明：英文优先使用非空 `notesEn`，缺失或空白回退 `notes`；中文始终使用 `notes`。不改变构建号比较与附件校验。

生成时可追加 `--notes-en /absolute/path/update-notes.en.md`；未指定时不输出该字段。GitHub Release 正文保持中文。历史页面及展开的完整发布说明仍直接显示原始 Release Markdown，不额外下载各版本 JSON。

本地更新回归命令需同时编译语言支持文件：

```sh
xcrun swiftc -parse-as-library Sources/TDSCarKitCore/Localization.swift App/AppReleaseService.swift Tools/UpdateSmoke.swift -o /tmp/carwithin-update-smoke
/tmp/carwithin-update-smoke
```

## 未签名 IPA 与全能签覆盖更新（2026-11-27）

### 打包身份

| 用途 | Bundle ID |
| --- | --- |
| 作者本机开发、手机测试与续签 | `com.xmz28.SameDeviceCarPlayPoC` |
| 公开 Release 未签名 IPA | `com.hanlinzhou.SameDeviceCarPlayPoC` |

本地工程即使选择 Release，也不代表已使用公开 ID。公开打包应在独立构建目录明确指定 `PRODUCT_BUNDLE_IDENTIFIER=com.hanlinzhou.SameDeviceCarPlayPoC`，关闭签名；最终检查 IPA 内 Payload/*.app/Info.plist 的 CFBundleIdentifier，而不是只看工程或附件名称。版本和构建号仍从 App/Info.plist 读取。确认最终包不含开发签名和 embedded.mobileprovision，再从该 IPA 生成 ios-update.json、大小和 SHA-256。测试安装包不能直接作为公开附件上传。

### 可用于 Release 的用户说明

使用全能签更新时，下载新版未签名 IPA，沿用上一次安装时的 Bundle ID 和兼容的签名配置，重新签名后直接覆盖安装，通常无需删除旧版，可保留设置和应用数据。若以前修改过 Bundle ID，本次仍填写相同的自定义 ID；不要为了更新临时换一个。签名工具的具体按钮名称以实际版本为准。

保持 Bundle ID 是覆盖更新的必要条件之一，并非唯一条件。签名所属 Team、App ID 前缀及描述文件授权不兼容时，系统仍可能拒绝覆盖；证书更换也不必然意味着需要卸载。失败时先核对签名配置，保留旧 App；改用另一 Bundle ID 通常会安装为另一个 App，数据不自动迁移。尚未对用户的具体全能签版本和证书组合进行实机覆盖验收。

应用内“发现更新/下载安装包”与“系统覆盖安装”是两步：本项目按固定产品和构建号发现更新，最终安装由全能签及 iOS 签名校验完成。

依据：[Apple 签名授权排障](https://developer.apple.com/documentation/bundleresources/diagnosing-issues-with-entitlements)、[Apple Bundle ID 说明](https://developer.apple.com/documentation/BundleResources/Information-Property-List/CFBundleIdentifier)。
