# updates/ 静态更新清单

本目录存放与最新 Release 附件**内容相同**的更新清单，作为 GitHub Releases API 不可达时的回退发现通道（客户端先查 API，失败后按 jsDelivr → raw 读取本目录文件）。首次发布 v1.2.2 前本目录可以只有本说明文件；从首个 Release 起每次发版同步更新。

| 文件 | 附件对应 | 生成方式 |
| --- | --- | --- |
| `ios-update.json` | Release `v*` 附件 `ios-update.json` | `python3 Tools/make_ios_update.py <ipa> --notes <md> --output updates/ios-update.json` |
| `android-update.json` | Release（`v*` 或 `android-v*`）附件 `update.json` | 复制该 Release 附件 `update.json` 的内容 |

## 发版同步步骤

1. 打包、上传 IPA/APK 与清单附件到正式 Release，并设为 Latest（规则见 [UPDATE-PROTOCOL.md](../UPDATE-PROTOCOL.md)）。
2. 把与附件完全相同的 JSON 提交进本目录并推送 main（建议与发版同一提交序列，先推 main 再传附件亦可——客户端 API 路径会先失败再回退，不会读到旧版本号造成降级提示，因为回退清单里的 `build` 只有高于本机才提示）。
3. 不要手工改字段：`version`/`build`/`size`/`sha256`/`releaseTag` 必须与 Release 附件和安装包一致，客户端会做全量校验，不一致直接报「版本信息无效」。

## 已知边界

- 静态清单只承载最新版本，App 内「版本记录」历史页仍依赖 Releases API。
- Android 静态清单缺少历史正文字段，回退路径下的 Release 正文为空，短说明（`notes`）正常显示。
- 镜像默认列表与覆盖方式见 UPDATE-PROTOCOL.md「国内镜像与静态清单」一节。
