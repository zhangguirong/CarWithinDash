# CarWithinDash · 三阳 HUSKY 150/300 + HondaDash 风格 UI

本仓库是 `xmz28/CarWithin` 的完整源码分支（不是补丁仓库），基线为上游 `21d408c`（iOS 1.2.1 build 29 线，2026-12-20）。
在最新上游之上只保留两类改动，其余代码与上游一致：

1. **三阳哈士奇 150 / 300 适配**：输出档位 `SYM_HUSKY_150` / `SYM_HUSKY_300`（iOS 端 `.symHusky150` / `.symHusky300`，rawValue 73/74），
   统一 10920/10921 端口、按档位区分包名（`net.easyconn.carman.motofun` / `com.yunpiansong.motofun`）、
   150 保持 800×352 / 20fps / 1.5Mbps，300 用 1600×704 超采样 / 30fps / 4Mbps；
   Android 端在视频预览层叠加时钟 / 电量 / 网络角标。
2. **HondaDash 风格 3 Tab 仪表盘 UI 壳**（iOS + Android）：底部 `显示设置` / `WiFi 设置` / `设置` 三个 Tab，
   深海军蓝 + 蓝白渐变、玻璃卡、胶囊按钮，保留 CarWithin 名称与原设置页全部功能；不改协议与投屏逻辑。

早期的「无线车机身份（方案 C / B）」实验代码**未**带入本分支。

## 改动文件

- iOS：`App/DashboardUI.swift`（新增）、`App/ReceiverViewController.swift`、`TDSCarKit.xcodeproj/project.pbxproj`、
  `App/MotorcycleProfile.swift`、`App/PxcConnection.swift`、`App/CfmotoOutput.swift`、`Tools/MotorcycleProtocolSmoke.swift`
- Android：`android/.../DashboardUI.kt`（新增）、`res/drawable/ic_dashboard_wifi.xml`（新增）、`ui/theme/Theme.kt`、
  `MainActivity.kt`、`InstrumentOutput.kt`、`StreamProfile.java`、`TailingConnection.java`、`TailingProtocol.java`、
  `P2pController.java`、`ProjectionService.kt`

## 云端出包（与 CarWithinSym300 相同的打包方式）

| 文件 | 用途 |
|---|---|
| `.github/workflows/build-android.yml` | GitHub Actions：`ubuntu-latest` + JDK 21 编 debug APK |
| `.github/workflows/build-ios.yml` | GitHub Actions：`macos-15` 编未签名 IPA（自动注入 MFi 身份） |
| `codemagic.yaml` | Codemagic：`husky-unsigned-ipa` 工作流编未签名 IPA |

- 推送 `main` 或手动 Run workflow 触发；产物名仍为 `CarWithin-HUSKY-debug.apk` / `CarWithin-HUSKY-unsigned.ipa`。
- iOS 产物未签名，需自行用 Sideloadly 签名安装（已注入 MFi 配件身份 `certificate.p7b` / `leaf.cer` / `private.x963`）。

代码按上游 AGPL-3.0 开源，请保留上游署名与协议。
