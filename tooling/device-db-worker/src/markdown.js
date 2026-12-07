/** Issue/评论里的 JSON：去掉诊断正文/附件字段，避免重复撑爆 */
export function bodyJsonForIssue(body) {
  if (!body || typeof body !== "object") return body;
  const rest = { ...body };
  delete rest.diagnose_excerpt;
  delete rest.diagnose_file;
  delete rest.diagnose_file_b64;
  delete rest.diagnose_gist_url;
  // 测开关日志已在正文单独区块，结构化数据里去掉避免重复撑爆
  if (rest.switch_test && typeof rest.switch_test === "object") {
    const st = { ...rest.switch_test };
    delete st.log_excerpt;
    rest.switch_test = st;
  }
  return rest;
}

/** 可读短标题：市场名优先，附 device/model；无 preferred 标「需人工」 */
export function issueTitle(body) {
  const id = body.identity || {};
  const kind = body.kind === "device-adapt" ? "device-adapt" : "device-report";
  const market = String(id.marketname || "").trim();
  const device = String(id.device || "").trim();
  const model = String(id.model || "").trim();
  const codes = [device, model].filter(Boolean).join("/");
  const noPref = kind === "device-adapt" && !(body.preferred && body.preferred.path);
  let title;
  if (market && codes) title = `[${kind}] ${market} (${codes})`;
  else if (market) title = `[${kind}] ${market}`;
  else title = `[${kind}] ${codes || "unknown"}`;
  if (noPref) title += " · 需人工";
  if (title.length > 90) title = `${title.slice(0, 87)}...`;
  return title;
}

export function issueMarkdown(body) {
  const id = body.identity || {};
  const pref = body.preferred || {};
  const active = body.active || {};
  const lines = [
    "<!-- qsc-device-db auto -->",
    `<!-- dedupe_key=${body.dedupe_key} device=${id.device} model=${id.model} kind=${body.kind} -->`,
    "",
    "## 机型",
    "",
    `| 项 | 值 |`,
    `| --- | --- |`,
    `| 市场名 | ${id.marketname || "—"} |`,
    `| device / model | \`${id.device || "?"}\` / \`${id.model || "?"}\` |`,
    `| 品牌 | ${id.brand || id.manufacturer || "—"} |`,
    `| SoC / platform | ${id.soc || "—"} / ${id.platform || id.board || "—"} |`,
    `| 系统 | Android ${id.release || "?"} · SDK ${id.sdk || "?"} · \`${id.incremental || id.display_id || ""}\` |`,
    `| ROM | ${id.rom || "未识别"} |`,
    "",
    "## 停充节点",
    "",
  ];
  if (pref.path) {
    lines.push(
      `- **preferred**：\`${pref.path}\` · start=\`${pref.start ?? ""}\` · stop=\`${pref.stop ?? ""}\``,
    );
  } else {
    lines.push(
      "- **preferred**：（无）",
      "",
      "> ⚠️ 测开关未写出可用节点（或本机无可用停充节点）。请结合诊断摘要人工排查；候选列表仅供参考。",
    );
  }
  if (Array.isArray(body.candidates) && body.candidates.length) {
    lines.push("", "### 候选节点（list_switch）", "");
    for (const c of body.candidates.slice(0, 20)) {
      lines.push(`- \`${c}\``);
    }
  }
  if (active.path) {
    lines.push(
      `- **active（实际生效）**：\`${active.path}\` · start=\`${active.start ?? ""}\` · stop=\`${active.stop ?? ""}\``,
    );
  }
  if (body.switch_test && typeof body.switch_test === "object") {
    const st = body.switch_test;
    const bits = [];
    if (st.path) bits.push(`\`${st.path}\``);
    if (typeof st.ok === "boolean") bits.push(`ok=${st.ok}`);
    if (st.result) bits.push(`result=\`${st.result}\``);
    if (st.status) bits.push(`status=\`${st.status}\``);
    if (bits.length) {
      lines.push(`- **测开关**：${bits.join(" · ")}`);
    }
  }
  if (body.module_version) {
    lines.push("", `模块版本：\`${body.module_version}\``);
  }
  if (body.switch_test && body.switch_test.log_excerpt) {
    lines.push(
      "",
      "## 测开关日志",
      "",
      "```text",
      String(body.switch_test.log_excerpt),
      "```",
    );
  }
  if (body.diagnose_gist_url) {
    lines.push(
      "",
      "## 诊断原文件",
      "",
      `- 完整附件（超限，Gist）：${body.diagnose_gist_url}`,
    );
  }
  if (body.diagnose_excerpt) {
    const diag = String(body.diagnose_excerpt);
    const title =
      body.diagnose_truncated || body.diagnose_gist_url
        ? "## 诊断摘要（已截断）"
        : "## 诊断";
    lines.push("", title, "", "```text", diag, "```");
    if (body.diagnose_truncated && !body.diagnose_gist_url) {
      lines.push(
        "",
        "> 诊断原文已截断，完整文件未成功附上；可请用户提供 `/sdcard/qsc_diagnose.txt`。",
      );
    }
  } else if (!body.diagnose_gist_url) {
    lines.push("", "## 诊断", "", "_（无）_");
  }
  lines.push(
    "",
    "## 结构化数据",
    "",
    "```json",
    JSON.stringify(bodyJsonForIssue(body), null, 2),
    "```",
  );
  return lines.join("\n");
}

export function commentMarkdown(body) {
  const id = body.identity || {};
  const pref = body.preferred || {};
  const active = body.active || {};
  const lines = [
    "<!-- qsc-device-db auto-comment -->",
    `<!-- dedupe_key=${body.dedupe_key} device=${id.device} model=${id.model} kind=${body.kind} -->`,
    "",
    "> 机器人无法在 Issue 里跟人对话；同机型新材料追加于此，便于人工与自动汇合。",
    "",
    `**时间**：${body.reported_at || "—"}`,
    `**市场名**：${id.marketname || "—"} · \`${id.device || "?"}\` / \`${id.model || "?"}\``,
    `**ROM**：${id.rom || "未识别"} · build \`${id.incremental || id.display_id || "?"}\` · fp \`${id.fp_short || "?"}\``,
  ];
  if (pref.path) {
    lines.push(
      `**preferred**：\`${pref.path}\` · start=\`${pref.start ?? ""}\` · stop=\`${pref.stop ?? ""}\``,
    );
  }
  if (active.path) {
    lines.push(
      `**active**：\`${active.path}\` · start=\`${active.start ?? ""}\` · stop=\`${active.stop ?? ""}\``,
    );
  }
  if (body.diagnose_gist_url) {
    lines.push(`**诊断原文件（超限）**：${body.diagnose_gist_url}`);
  }
  if (body.diagnose_excerpt) {
    const sum =
      body.diagnose_truncated || body.diagnose_gist_url ? "诊断摘要（已截断）" : "诊断";
    lines.push("", `<details><summary>${sum}</summary>`, "", "```text");
    lines.push(String(body.diagnose_excerpt));
    lines.push("```", "", "</details>");
  }
  lines.push("", "<details><summary>结构化数据</summary>", "", "```json");
  lines.push(JSON.stringify(bodyJsonForIssue(body), null, 2));
  lines.push("```", "", "</details>");
  return lines.join("\n");
}
