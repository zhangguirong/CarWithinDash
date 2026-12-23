// CarWithinDash 报错上报网关（Cloudflare Worker）。
//
// 职责：App → 本 Worker → GitHub 私有仓 Issues。
// - 校验共享密钥（X-Report-Key）与 payload；
// - 按 deviceId 每天限流（通过 GitHub 检索当天已建 Issue 数，无需 KV）；
// - 24h 内同签名 Issue 查重：已存在则追加评论（带本次上下文），否则新建 Issue。
//
// 部署见同目录 README.md。secrets：GITHUB_TOKEN、REPORT_KEY（wrangler secret put）。

const MAX_BATCH = 10;
const MAX_EVENT_BYTES = 64 * 1024;
const REQUIRED_FIELDS = ["platform", "appVersion", "device", "osVersion", "profile", "errType", "msg", "deviceId"];

const JSON_HEADERS = { "Content-Type": "application/json" };
const resp = (body, status = 200) => new Response(JSON.stringify(body), { status, headers: JSON_HEADERS });

export default {
  async fetch(request, env) {
    if (request.method !== "POST") return resp({ error: "method not allowed" }, 405);
    const url = new URL(request.url);
    if (url.pathname !== "/report") return resp({ error: "not found" }, 404);

    // 共享密钥：防扫描垃圾；泄露影响 = 多收垃圾 Issue，可随时换
    if (!env.REPORT_KEY || request.headers.get("X-Report-Key") !== env.REPORT_KEY) {
      return resp({ error: "unauthorized" }, 401);
    }

    let reports;
    try {
      const raw = await request.text();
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
        results.push(await handleReport(env, report));
      } catch (e) {
        results.push({ accepted: false, reason: "gateway_error: " + (e?.message || e) });
      }
    }
    // 全部按 200 返回；每条内含 accepted 标记。客户端收到 2xx 即删除队列，失败条目由网关侧负责。
    return resp({ results });
  },
};

async function handleReport(env, report) {
  if (typeof report !== "object" || report === null) return { accepted: false, reason: "not an object" };
  if (JSON.stringify(report).length > MAX_EVENT_BYTES) return { accepted: false, reason: "event too large" };
  for (const field of REQUIRED_FIELDS) {
    if (typeof report[field] !== "string" || report[field].length === 0) {
      return { accepted: false, reason: "missing field: " + field };
    }
  }

  const [owner, repo] = (env.GITHUB_REPO || "").split("/");
  if (!owner || !repo) return { accepted: false, reason: "gateway misconfigured: GITHUB_REPO" };

  const gh = (path, init = {}) => github(env, path, init);

  // --- 限流：该 deviceId 当天已建 Issue 数 ---
  const today = new Date().toISOString().slice(0, 10);
  const limit = parseInt(env.MAX_PER_DEVICE_PER_DAY || "20", 10);
  // 结构分隔符用字面量 +，仅对取值做编码（整体 encodeURIComponent 会把 + 编成 %2B，破坏搜索语法）
  const deviceQuery =
    `repo:${encodeURIComponent(owner + "/" + repo)}` +
    `+type:issue+created:%3E=${today}` +
    `+in:body+%22${encodeURIComponentSafe(report.deviceId)}%22`;
  const deviceSearch = await gh(`/search/issues?q=${deviceQuery}&per_page=1`);
  if (deviceSearch.ok) {
    const found = (await deviceSearch.json()).total_count || 0;
    if (found >= limit) return { accepted: false, reason: "rate limited: " + found + " issues today for device" };
  }

  // --- 查重：24h 内同签名（errType + msg 前 80 字符）---
  const signature = signatureOf(report);
  const since = new Date(Date.now() - 24 * 3600 * 1000).toISOString().slice(0, 10);
  const dupQuery =
    `repo:${encodeURIComponent(owner + "/" + repo)}` +
    `+type:issue+created:%3E=${since}+in:body` +
    `+%22${encodeURIComponentSafe(signature)}%22`;
  const dupSearch = await gh(`/search/issues?q=${dupQuery}&per_page=1&sort=created&order=desc`);
  const dupJson = dupSearch.ok ? await dupSearch.json() : { total_count: 0, items: [] };

  const context = prettyContext(report);
  if ((dupJson.total_count || 0) > 0 && dupJson.items?.[0]?.number) {
    const number = dupJson.items[0].number;
    await gh(`/repos/${owner}/${repo}/issues/${number}/comments`, { body: JSON.stringify({ body: "## 再次出现\n\n```\n" + context + "\n```" }) });
    return { accepted: true, deduped: true, issue: number };
  }

  // --- 确保 labels 存在（幂等，失败忽略）---
  const labels = [
    report.platform,
    "v" + String(report.appVersion).replace(/^v/, ""),
    report.errType,
  ].filter((l) => /^[\w.\-+\u4e00-\u9fa5]{1,50}$/.test(l));
  for (const label of labels) {
    await gh(`/repos/${owner}/${repo}/labels`, { body: JSON.stringify({ name: label }) }).catch(() => {});
  }

  // --- 新建 Issue ---
  const title = `[${report.platform}] ${report.errType} — ${report.msg.slice(0, 80)}`;
  const created = await gh(`/repos/${owner}/${repo}/issues`, {
    body: JSON.stringify({ title, body: "## 报错详情\n\n```\n" + context + "\n```", labels }),
  });
  if (!created.ok) return { accepted: false, reason: "github error: " + created.status };
  return { accepted: true, issue: (await created.json()).number };
}

function signatureOf(report) {
  return `${report.platform}|${report.errType}|${String(report.msg).slice(0, 80)}`;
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

async function github(env, path, init = {}) {
  const headers = {
    Authorization: "Bearer " + env.GITHUB_TOKEN,
    Accept: "application/vnd.github+json",
    "Content-Type": "application/json",
    "User-Agent": "carwithin-telemetry-gateway",
    ...(init.headers || {}),
  };
  // 带 body 的调用默认按 POST 发（labels / issue / comment 等写操作）
  const method = init.method || (init.body ? "POST" : "GET");
  return fetch("https://api.github.com" + path, { ...init, method, headers });
}
