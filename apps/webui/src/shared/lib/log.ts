import { LogLevel, isLogLevel } from "@/shared/config/enums";
import { i18n } from "@/shared/i18n";

const LEVEL_TAG = /\[(INFO|WARN|ERROR|DEBUG)\]/i;
/** 模块新日志：`… qsc_event=stop_temp`；优先于中英短语 */
const EVENT_RE = /\bqsc_event=([a-z0-9_]+)\b/i;
/** 一轮停充起点 — 兼容无标记的旧中英日志 */
const STOP_RE =
  /停止充电|按\s*App\s*停充|charging stopped|stopped charging|foreground app stopped charging/i;
/** 一轮停充结束 — 兼容无标记的旧中英日志 */
const RESUME_RE =
  /恢复充电|清除停充状态|charging resumed|charge-stop state|charger unplugged|keeping the charge-stop|forcing charging to resume|module (?:is )?off|模块已关闭/i;
const TS_RE = /^(\d{4}-\d{2}-\d{2})_(\d{2}:\d{2}):\d{2}\s*/;

type LogEvent =
  | "stop"
  | "stop_temp"
  | "stop_app"
  | "stop_level"
  | "stop_failed"
  | "resume"
  | "resume_temp"
  | "resume_force"
  | "resume_failed"
  | "unplug"
  | "unplug_keep"
  | "unplug_clear"
  | "unplug_restore_failed"
  | "module_off"
  | "module_off_failed"
  | string;

const t = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

function emptyHints(): Set<string> {
  return new Set([
    "",
    t("webui.log.empty"),
    t("webui.log.empty_hint"),
    t("webui.store.log.empty_hint"),
    t("webui.store.status.empty_log"),
    // 兼容旧硬编码空提示
    "暂无日志",
    "暂无日志（触发功能后才会写入）",
  ]);
}

export type LogSessionOutcome =
  "ongoing" | "resumed" | "unplugged" | "disabled" | "failed" | "misc";

export interface LogEntry {
  raw: string;
  level: LogLevel;
  /**
   * 会话筛选时：等级与筛选不一致，但是停充/恢复边界，作弱化「上下文」展示。
   * 平铺模式不使用。
   */
  context?: boolean;
}

export interface LogSession {
  id: string;
  title: string;
  /** 仍在停充、未见收束（兼容旧字段） */
  open: boolean;
  /** 会话结果：停充中 / 已恢复 / 已拔线 / 已关闭 / 停充失败 / 杂项 */
  outcome: LogSessionOutcome;
  hasError: boolean;
  hasWarn: boolean;
  /** 状态 + 事件标签；首项为 outcome 主徽章 */
  badges: string[];
  entries: LogEntry[];
}

export function parseLogLevel(line: string): LogLevel {
  const m = line.match(LEVEL_TAG);
  if (!m) return LogLevel.Info;
  const v = m[1]!.toLowerCase();
  return isLogLevel(v) ? v : LogLevel.Info;
}

export function parseLogEvent(raw: string): LogEvent | null {
  const m = EVENT_RE.exec(raw);
  return m?.[1]?.toLowerCase() ?? null;
}

function isStopEvent(ev: LogEvent | null): boolean {
  return !!ev && (ev === "stop" || ev.startsWith("stop_"));
}

function isCloseEvent(ev: LogEvent | null): boolean {
  if (!ev) return false;
  return (
    ev === "resume" ||
    ev.startsWith("resume_") ||
    ev === "unplug" ||
    ev.startsWith("unplug_") ||
    ev === "module_off" ||
    ev === "module_off_failed"
  );
}

export function parseLogText(text: string): LogEntry[] {
  const raw = String(text || "").trim();
  if (emptyHints().has(raw)) return [];
  return raw
    .split("\n")
    .map((line) => line.trimEnd())
    .filter(Boolean)
    .map((line) => ({ raw: line, level: parseLogLevel(line) }));
}

export function filterLogEntries(entries: LogEntry[], level: string): LogEntry[] {
  if (!level) return entries;
  return entries.filter((e) => e.level === level);
}

/** 停充/恢复边界行 */
export function isSessionBoundaryLine(raw: string): boolean {
  const ev = parseLogEvent(raw);
  if (isStopEvent(ev) || isCloseEvent(ev)) return true;
  return STOP_RE.test(raw) || RESUME_RE.test(raw);
}

function isStopLine(raw: string): boolean {
  const ev = parseLogEvent(raw);
  if (isStopEvent(ev)) return true;
  if (isCloseEvent(ev)) return false;
  return STOP_RE.test(raw);
}

function isCloseLine(raw: string): boolean {
  const ev = parseLogEvent(raw);
  if (isCloseEvent(ev)) return true;
  if (isStopEvent(ev)) return false;
  return RESUME_RE.test(raw);
}

/**
 * 会话模式：先全量 groupLogSessions，再按等级滤行。
 * - 匹配行：level === filter
 * - 上下文边界：停充/恢复且等级不匹配 → 保留并标记 context（弱化展示）
 * - 无任何匹配行的会话丢弃（仅剩上下文也不保留）
 */
export function filterLogSessions(sessions: LogSession[], level: string): LogSession[] {
  if (!level) {
    return sessions.map((s) => ({
      ...s,
      entries: s.entries.map((e) => (e.context ? { raw: e.raw, level: e.level } : e)),
    }));
  }
  return sessions
    .map((session) => {
      const entries: LogEntry[] = [];
      let hasMatch = false;
      for (const e of session.entries) {
        if (e.level === level) {
          entries.push({ raw: e.raw, level: e.level, context: false });
          hasMatch = true;
        } else if (isSessionBoundaryLine(e.raw)) {
          entries.push({ raw: e.raw, level: e.level, context: true });
        }
      }
      if (!hasMatch) return null;
      const next: LogSession = {
        ...session,
        entries,
        hasError: entries.some((e) => !e.context && e.level === LogLevel.Error),
        hasWarn: entries.some((e) => !e.context && e.level === LogLevel.Warn),
        badges: [],
      };
      next.badges = deriveSessionBadges(next);
      return next;
    })
    .filter((s): s is LogSession => s !== null);
}

function extractClock(raw: string): string {
  const m = TS_RE.exec(raw);
  return m?.[2] || "";
}

function shortTitle(raw: string): string {
  return raw
    .replace(TS_RE, "")
    .replace(/\[(INFO|WARN|ERROR|DEBUG)\]\s*/i, "")
    .replace(/\s*qsc_event=[a-z0-9_]+\s*/gi, " ")
    .trim()
    .slice(0, 72);
}

function briefReason(raw: string): string {
  return shortTitle(raw).slice(0, 48);
}

function closeTailLabel(raw: string): string {
  const ev = parseLogEvent(raw);
  if (ev === "module_off" || /模块已关闭|module (?:is )?off/i.test(raw)) {
    return t("webui.log.close.disabled");
  }
  if (
    ev === "unplug" ||
    ev === "unplug_clear" ||
    ev === "unplug_keep" ||
    /清除停充|charger unplugged|charge-stop state/i.test(raw)
  ) {
    return t("webui.log.close.unplug");
  }
  return t("webui.log.close.resume");
}

function bumpFlags(session: LogSession, e: LogEntry) {
  if (e.level === LogLevel.Error) session.hasError = true;
  if (e.level === LogLevel.Warn) session.hasWarn = true;
}

function hasRealStop(entries: LogEntry[]): boolean {
  return entries.some((e) => {
    const ev = parseLogEvent(e.raw);
    return (isStopEvent(ev) && ev !== "stop_failed") || (!ev && STOP_RE.test(e.raw));
  });
}

function detectOutcome(
  session: Pick<LogSession, "id" | "open" | "entries">,
): LogSessionOutcome {
  if (session.id === "orphan") return "misc";
  if (session.open) {
    const blob = session.entries.map((e) => e.raw).join("\n");
    const looksFailed =
      session.entries.some((e) => parseLogEvent(e.raw) === "stop_failed") ||
      /停充节点无效|无可用停充节点|停止充电失败|no valid charge-control node/i.test(blob);
    if (looksFailed && !hasRealStop(session.entries)) return "failed";
    return "ongoing";
  }
  const close = [...session.entries].reverse().find((e) => isCloseLine(e.raw));
  const raw = close?.raw || "";
  const ev = parseLogEvent(raw);
  if (ev === "module_off" || /模块已关闭|module (?:is )?off/i.test(raw))
    return "disabled";
  if (
    ev === "unplug" ||
    ev === "unplug_clear" ||
    ev === "unplug_keep" ||
    /清除停充|保留停充状态|已拔出充电器|charger unplugged|keeping the charge-stop/i.test(
      raw,
    )
  ) {
    return "unplugged";
  }
  if (
    ev === "stop_failed" ||
    /停止充电失败|停充节点无效|无可用停充节点|no valid charge-control node/i.test(raw)
  ) {
    return "failed";
  }
  return "resumed";
}

function outcomeLabel(outcome: LogSessionOutcome): string {
  return t(`webui.log.outcome.${outcome}`);
}

/** 时间线标题：`10:01 …停止充电 → 10:05 恢复` / `· 停充中` */
export function formatSessionTitle(
  entries: LogEntry[],
  open: boolean,
  orphan = false,
  outcome?: LogSessionOutcome,
): string {
  if (orphan || outcome === "misc") return t("webui.log.other");
  const stop = entries.find((x) => isStopLine(x.raw));
  const resume = entries.find((x) => isCloseLine(x.raw));
  const stopClock = stop ? extractClock(stop.raw) : "";
  const stopBrief = stop ? briefReason(stop.raw) : t("webui.log.stop");
  const head = [stopClock, stopBrief].filter(Boolean).join(" ");
  const state = outcome ?? (open ? "ongoing" : "resumed");
  if (state === "ongoing" || !resume) {
    return t("webui.log.title_ongoing", { head });
  }
  const resumeClock = extractClock(resume.raw);
  const tail = [resumeClock, closeTailLabel(resume.raw)].filter(Boolean).join(" ");
  return t("webui.log.title_closed", { head, tail });
}

/**
 * 会话标签：首项为 outcome 主状态；成功停充再附「已停充」；其后按事件追加。
 */
export function deriveSessionBadges(
  session: Pick<
    LogSession,
    "id" | "open" | "outcome" | "hasError" | "hasWarn" | "entries"
  >,
): string[] {
  const outcome = session.outcome || detectOutcome(session);
  const badges: string[] = [outcomeLabel(outcome)];

  if (outcome === "misc") {
    if (session.hasError) badges.push(t("webui.log.badge_error"));
    else if (session.hasWarn) badges.push(t("webui.log.badge_warn"));
    return badges;
  }

  const events = session.entries
    .map((e) => parseLogEvent(e.raw))
    .filter(Boolean) as LogEvent[];
  const blob = session.entries.map((e) => e.raw).join("\n");
  const hasStop =
    events.some((ev) => isStopEvent(ev) && ev !== "stop_failed") || STOP_RE.test(blob);
  if (hasStop) badges.push(t("webui.log.badge.stopped"));

  if (
    events.includes("stop_temp") ||
    /触发(?:温度停充|开关温控)：停止充电|temperature (?:stop|control): charging stopped/i.test(
      blob,
    )
  ) {
    badges.push(t("webui.log.badge.thermal_stop"));
  } else if (
    events.includes("stop_app") ||
    /按\s*App\s*停充|foreground app stopped charging/i.test(blob)
  ) {
    badges.push(t("webui.log.badge.app_stop"));
  } else if (hasStop) {
    badges.push(t("webui.log.badge.level_stop"));
  }

  if (
    events.includes("resume_force") ||
    /强制恢复充电|忽略温(?:度停充|控)\/应用停充|forcing charging to resume/i.test(blob)
  ) {
    badges.push(t("webui.log.badge.force_resume"));
  } else if (
    events.includes("unplug_clear") ||
    /清除停充状态|charge-stop state cleared|nodes restored/i.test(blob)
  ) {
    badges.push(t("webui.log.badge.unplug_clear"));
  } else if (
    events.includes("module_off") ||
    /模块已关闭|module (?:is )?off/i.test(blob)
  ) {
    badges.push(t("webui.log.badge.module_off"));
  } else if (
    events.includes("resume_temp") ||
    /触发(?:温度停充|开关温控)：恢复充电|temperature (?:stop|control): charging resumed/i.test(
      blob,
    )
  ) {
    badges.push(t("webui.log.badge.thermal_resume"));
  } else if (
    events.includes("unplug_keep") ||
    /保留停充状态|keeping the charge-stop/i.test(blob)
  ) {
    badges.push(t("webui.log.badge.unplug_keep"));
  }

  if (session.hasError) badges.push(t("webui.log.badge_error"));
  else if (session.hasWarn) badges.push(t("webui.log.badge_warn"));

  return badges;
}

/** 按「停充 → 恢复/清除」折叠为一轮会话；最新在前。停充前的其它日志单独成组。 */
export function groupLogSessions(entries: LogEntry[]): LogSession[] {
  const sessions: LogSession[] = [];
  let current: LogSession | null = null;
  const orphan: LogEntry[] = [];

  const pushCurrent = () => {
    if (current) {
      current.outcome = detectOutcome(current);
      current.open = current.outcome === "ongoing";
      current.title = formatSessionTitle(
        current.entries,
        current.open,
        false,
        current.outcome,
      );
      current.badges = deriveSessionBadges(current);
      sessions.push(current);
      current = null;
    }
  };

  for (const e of entries) {
    if (isStopLine(e.raw)) {
      pushCurrent();
      current = {
        id: `s${sessions.length}-${e.raw.length}`,
        title: "",
        open: true,
        outcome: "ongoing",
        hasError: false,
        hasWarn: false,
        badges: [],
        entries: [e],
      };
      bumpFlags(current, e);
      continue;
    }
    if (isCloseLine(e.raw) && current) {
      current.entries.push(e);
      bumpFlags(current, e);
      current.open = false;
      pushCurrent();
      continue;
    }
    if (current) {
      current.entries.push(e);
      bumpFlags(current, e);
    } else {
      orphan.push(e);
    }
  }
  pushCurrent();

  const latestFirst = sessions.reverse();
  if (orphan.length) {
    const orphanSession: LogSession = {
      id: "orphan",
      title: formatSessionTitle(orphan, false, true, "misc"),
      open: false,
      outcome: "misc",
      hasError: orphan.some((x) => x.level === LogLevel.Error),
      hasWarn: orphan.some((x) => x.level === LogLevel.Warn),
      badges: [],
      entries: orphan,
    };
    orphanSession.badges = deriveSessionBadges(orphanSession);
    latestFirst.push(orphanSession);
  }
  return latestFirst;
}
