# TelemetryGateway — CarWithinDash 报错上报网关

Cloudflare Worker，把 App 上报的关键报错写入 GitHub 私有仓 Issues。
设计文档：`车/docs/CarWithinDash-日志上报功能设计.md`。

```
App（报错落盘 JSONL 队列）→ 下次冷启动批量 POST → 本 Worker → GitHub 私有仓 Issues
```

## 一、一次性准备

### 1. 建 GitHub 私有仓

新建 **私有** 仓库 `zhangguirong/CarWithinDash-telemetry`（空仓即可，报错以 Issue 形式进入）。

### 2. 建 fine-grained PAT

GitHub → Settings → Developer settings → Fine-grained personal access tokens → Generate：

- Repository access：**Only select repositories** → `CarWithinDash-telemetry`
- Permissions → Repository permissions → **Issues: Read and write**
- 有效期建议 90 天，到期前在 App 端日志看到 `github error: 401` 时轮换

### 3. 部署 Worker（免费额度即可）

```bash
cd TelemetryGateway
npx wrangler login
npx wrangler secret put GITHUB_TOKEN   # 粘贴上一步的 PAT
npx wrangler secret put REPORT_KEY     # 粘贴共享密钥（见下）
npx wrangler deploy
```

**共享密钥**（首次生成，App 与 Worker 两端一致）：

```
17bc4e146d01e02330e15bd7aa638bb3
```

> 该值已写入本 README，属"防垃圾"级别（泄露后果仅是多收垃圾 Issue），可随时用新值
> `wrangler secret put REPORT_KEY` 轮换并同步更新 App 常量后发新版。

### 4. 回填 App 常量

部署成功后 wrangler 会输出 workers.dev 地址（形如
`https://carwithin-telemetry.<你的子域>.workers.dev`），把两端常量填好：

- `android/.../Telemetry.kt`：`ENDPOINT`、`REPORT_KEY`
- （P1 iOS 对齐时同样两个值）

然后正常提交发版即可。

## 二、验收

```bash
curl -X POST https://carwithin-telemetry.<子域>.workers.dev/report \
  -H "Content-Type: application/json" \
  -H "X-Report-Key: 17bc4e146d01e02330e15bd7aa638bb3" \
  -d '[{"platform":"android","appVersion":"test","device":"curl","osVersion":"-","profile":"-","errType":"manual","msg":"链路验收","deviceId":"testdev","v":1,"net":"yes","ts":0,"uptimeSec":0}]'
```

- 返回 `{"results":[{"accepted":true,"issue":N}]}`，私有仓出现对应 Issue；
- 30 秒内重发同 payload → 返回 `deduped:true`，原 Issue 多一条评论；
- 不带 `X-Report-Key` → 401。

## 三、Issue 字段约定

| 项 | 值 |
|---|---|
| 标题 | `[android] <errType> — <msg 前 80 字符>` |
| labels | 平台（android/ios）、`v<版本>`、errType（crash / instrument_session_end / manual / …） |
| 正文 | JSON 上下文 + stack（crash）+ 脱敏日志尾部 |

## 四、安全与运维

- **Token 只在 Worker**（Secret），APK 里只有共享密钥，泄露可轮换；
- 限流：单设备单日 20 个 Issue（超限静默丢弃并回 accepted:false）；客户端自身还有 10 分钟去重 + 每日 10 条；
- 轮换 PAT：`wrangler secret put GITHUB_TOKEN` 覆盖即可，无需重新部署；
- 成本 0 元：Worker 免费档（10 万请求/天）+ GitHub 私有仓 Issues。
