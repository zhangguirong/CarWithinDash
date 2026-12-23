// CarWithinDash 报错上报网关（腾讯云函数 SCF 版 · API 网关触发器）。
//
// 与 Cloudflare Worker 版（../worker.js）逻辑一致：App → 本函数 → GitHub 私有仓 Issues。
// - 校验共享密钥（X-Report-Key）与 payload；
// - 按 deviceId 每天限流（通过 GitHub 检索当天已建 Issue 数，无需额外存储）；
// - 24h 内同签名 Issue 查重：已存在则追加评论，否则新建 Issue。
//
// 环境变量（函数控制台「高级配置 → 环境变量」设置）：
//   GITHUB_TOKEN  fine-grained PAT，仅授 CarWithinDash-telemetry 的 Issues: Read and write
//   REPORT_KEY    与 App 端 Telemetry.kt 一致（17bc4e146d01e02330e15bd7aa638bb3）
//   GITHUB_REPO   "zhangguirong/CarWithinDash-telemetry"
//   MAX_PER_DEVICE_PER_DAY  默认 20，可选
//
// 运行环境要求：Node.js 18.15+（用全局 fetch 调 GitHub API）。

const MAX_BATCH = 10;
const MAX_EVENT_BYTES = 64 * 1024;
const REQUIRED_FIELDS = ["platform", "appVersion", "device", "osVersion", "profile", "errType", "msg", "deviceId"];

const resp = (body, status = 200) => ({
  isBase64Encoded: false,
  statusCode: status,
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify(body),
});

// API 网关触发事件：{ httpMethod, path, headers, body, isBase64Encoded, requestContext }
exports.main_handler = async (event) => {
  const method = (event.httpMethod || (event.requestContext && event.requestContext.httpMethod) || "GET").toUpperCase();
  // 函数 URL 场景：请求直接打到函数根路径（path 为 "/" 或空），也可能带子路径。本函数专用，
  // 只区分方法，不再做路径白名单（防扫描由共享密钥承担）。
  if (method !== "POST") return resp({ error: "method not allowed" }, 405);

  // 共享密钥：防扫描垃圾；泄露影响 = 多收垃圾 Issue，可随时换
  const headers = event.headers || {};
  const givenKey = headers["X-Report-Key"] || headers["x-report-key"] || "";
  if (!process.env.REPORT_KEY || givenKey !== process.env.REPORT_KEY) {
    return resp({ error: "unauthorized" }, 401);
  }

  let reports;
  try {
    const raw = event.isBase64Encoded
      ? Buffer.from(event.body || "", "base64").toString("utf8")
      : (event.body || "");
    if (raw.length > MAX_BATCH * MAX_EVENT_BYTES) return resp({ error: "payload too large" }, 413);
    reports = JSON.parse(raw);
    if (!Array.isArray(reports) || reports.length === 0 || reports.length > MAX_BATCH) {
      return resp({ error: "invalid batch" }, 400);
    }
  } catch {
    return resp({ error: "invalid json" }, 400);
  }

  const results = [];
  for (const report of reports) {
    try {
      results.push(await handleReport(report));
    } catch (e) {
      results.push({ accepted: false, reason: "gateway_error: " + (e && e.message || e) });
    }
  }
  // 全部按 200 返回；每条内含 accepted 标记。客户端收到 2xx 即删除队列，失败条目由网关侧负责。
  return resp({ results });
};

async function handleReport(report) {
  if (typeof report !== "object" || report === null) return { accepted: false, reason: "not an object" };
  if (JSON.stringify(report).length > MAX_EVENT_BYTES) return { accepted: false, reason: "event too large" };
  for (const field of REQUIRED_FIELDS) {
    if (typeof report[field] !== "string" || report[field].length === 0) {
      return { accepted: false, reason: "missing field: " + field };
    }
  }

  const repo = process.env.GITHUB_REPO || "";
  const [owner, name] = repo.split("/");
  if (!owner || !name) return { accepted: false, reason: "gateway misconfigured: GITHUB_REPO" };

  // --- 限流：该 deviceId 当天已建 Issue 数 ---
  const today = new Date().toISOString().slice(0, 10);
  const limit = parseInt(process.env.MAX_PER_DEVICE_PER_DAY || "20", 10);
  // 结构分隔符用字面量 +，仅对取值做编码（整体 encodeURIComponent 会把 + 编成 %2B，破坏搜索语法）
  const deviceQuery =
    `repo:${encodeURIComponent(repo)}` +
    `+type:issue+created:%3E=${today}` +
    `+in:body+%22${encodeURIComponentSafe(report.deviceId)}%22`;
  const deviceSearch = await gh(`/search/issues?q=${deviceQuery}&per_page=1`);
  if (deviceSearch.ok) {
    const found = (await deviceSearch.json()).total_count || 0;
    if (found >= limit) return { accepted: false, reason: "rate limited: " + found + " issues today for device" };
  }

  // --- 查重：24h 内同签名（platform + errType + msg 前 80 字符）---
  const signature = `${report.platform}|${report.errType}|${String(report.msg).slice(0, 80)}`;
  const since = new Date(Date.now() - 24 * 3600 * 1000).toISOString().slice(0, 10);
  const dupQuery =
    `repo:${encodeURIComponent(repo)}` +
    `+type:issue+created:%3E=${since}+in:body` +
    `+%22${encodeURIComponentSafe(signature)}%22`;
  const dupSearch = await gh(`/search/issues?q=${dupQuery}&per_page=1&sort=created&order=desc`);
  const dupJson = dupSearch.ok ? await dupSearch.json() : { total_count: 0, items: [] };

  const context = prettyContext(report);
  if ((dupJson.total_count || 0) > 0 && dupJson.items && dupJson.items[0] && dupJson.items[0].number) {
    const number = dupJson.items[0].number;
    await gh(`/repos/${repo}/issues/${number}/comments`, { body: JSON.stringify({ body: "## 再次出现\n\n```\n" + context + "\n```" }) });
    return { accepted: true, deduped: true, issue: number };
  }

  // --- 确保 labels 存在（幂等，失败忽略）---
  const labels = [
    report.platform,
    "v" + String(report.appVersion).replace(/^v/, ""),
    report.errType,
  ].filter((l) => /^[\w.\-+\u4e00-\u9fa5]{1,50}$/.test(l));
  for (const label of labels) {
    await gh(`/repos/${repo}/labels`, { body: JSON.stringify({ name: label }) }).catch(() => {});
  }

  // --- 新建 Issue ---
  const title = `[${report.platform}] ${report.errType} — ${report.msg.slice(0, 80)}`;
  const created = await gh(`/repos/${repo}/issues`, {
    body: JSON.stringify({ title, body: "## 报错详情\n\n```\n" + context + "\n```", labels }),
  });
  if (!created.ok) return { accepted: false, reason: "github error: " + created.status };
  return { accepted: true, issue: (await created.json()).number };
}

function encodeURIComponentSafe(s) {
  // GitHub search 对引号敏感：去掉双引号后再编码
  return encodeURIComponent(String(s).replace(/"/g, ""));
}

function prettyContext(report) {
  const ordered = {};
  for (const key of ["v", "platform", "appVersion", "device", "osVersion", "profile", "errType", "msg", "net", "ts", "deviceId", "uptimeSec"]) {
    if (report[key] !== undefined) ordered[key] = report[key];
  }
  let text = JSON.stringify(ordered, null, 2);
  if (report.stack) text += "\n\n### stack\n\n```\n" + String(report.stack).slice(0, 8000) + "\n```";
  if (report.logs) text += "\n\n### logs（已脱敏，尾部 200 行）\n\n```\n" + String(report.logs).slice(-32000) + "\n```";
  return text;
}

async function gh(path, init = {}) {
  const headers = {
    Authorization: "Bearer " + process.env.GITHUB_TOKEN,
    Accept: "application/vnd.github+json",
    "Content-Type": "application/json",
    "User-Agent": "carwithin-telemetry-gateway",
    ...(init.headers || {}),
  };
  // 带 body 的调用默认按 POST 发（labels / issue / comment 等写操作）
  const method = init.method || (init.body ? "POST" : "GET");
  return fetch("https://api.github.com" + path, { ...init, method, headers });
}
