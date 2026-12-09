import { beforeAll, describe, expect, it } from "vitest";
import { i18n } from "@/shared/i18n";
import { LogLevel } from "@/shared/config/enums";
import {
  deriveSessionBadges,
  filterLogSessions,
  formatSessionTitle,
  groupLogSessions,
  parseLogText,
} from "@/shared/lib/log";

const t = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

beforeAll(() => {
  // 日志样例仍是中文；展示文案走 i18n，单测固定 zh-CN 避免 CI 语言环境影响
  i18n.global.locale.value = "zh-CN";
});

describe("parseLogText", () => {
  it("parses leveled lines", () => {
    const entries = parseLogText(
      "2026-08-26_10:00:00 [INFO] a\n2026-08-26_10:00:01 [WARN] b\n",
    );
    expect(entries).toHaveLength(2);
    expect(entries[0]!.level).toBe(LogLevel.Info);
    expect(entries[1]!.level).toBe(LogLevel.Warn);
  });

  it("treats empty hints as no entries", () => {
    expect(parseLogText("暂无日志")).toEqual([]);
  });
});

describe("groupLogSessions", () => {
  it("folds stop→resume with timeline title; latest open first", () => {
    const entries = parseLogText(
      [
        "2026-08-26_10:00:00 [INFO] boot",
        "2026-08-26_10:01:00 [INFO] 电量80 停止充电 [/sys/x]",
        "2026-08-26_10:01:03 [WARN] drift",
        "2026-08-26_10:05:00 [INFO] 电量75 恢复充电 [/sys/x]",
        "2026-08-26_11:00:00 [INFO] 电量90 停止充电 [/sys/y]",
      ].join("\n"),
    );
    const sessions = groupLogSessions(entries);
    expect(sessions).toHaveLength(3);
    expect(sessions[0]!.open).toBe(true);
    expect(sessions[0]!.outcome).toBe("ongoing");
    expect(sessions[0]!.title).toMatch(
      new RegExp(`11:00.*停止充电.*${t("webui.log.outcome.ongoing")}`),
    );
    expect(sessions[0]!.badges).toEqual([
      t("webui.log.outcome.ongoing"),
      t("webui.log.badge.stopped"),
      t("webui.log.badge.level_stop"),
    ]);
    expect(sessions[0]!.entries.some((e) => /停止充电/.test(e.raw))).toBe(true);
    expect(sessions[1]!.open).toBe(false);
    expect(sessions[1]!.outcome).toBe("resumed");
    expect(sessions[1]!.entries).toHaveLength(3);
    expect(sessions[1]!.hasWarn).toBe(true);
    expect(sessions[1]!.badges).toEqual([
      t("webui.log.outcome.resumed"),
      t("webui.log.badge.stopped"),
      t("webui.log.badge.level_stop"),
      t("webui.log.badge_warn"),
    ]);
    expect(sessions[1]!.title).toMatch(/10:01.*停止充电.*→.*10:05.*恢复/);
    expect(sessions[2]!.id).toBe("orphan");
    expect(sessions[2]!.outcome).toBe("misc");
    expect(sessions[2]!.title).toBe(t("webui.log.other"));
    expect(sessions[2]!.badges).toEqual([t("webui.log.outcome.misc")]);
    expect(sessions[2]!.entries).toHaveLength(1);
  });

  it("treats App stop and unplug clear as 已拔线", () => {
    const entries = parseLogText(
      [
        "2026-08-26_12:00:00 [INFO] 电量88 按 App 停充 [/sys/x]",
        "2026-08-26_12:10:00 [INFO] 已拔出充电器，还原充电节点并清除停充状态 [/sys/x]",
      ].join("\n"),
    );
    const sessions = groupLogSessions(entries);
    expect(sessions).toHaveLength(1);
    expect(sessions[0]!.open).toBe(false);
    expect(sessions[0]!.outcome).toBe("unplugged");
    expect(sessions[0]!.title).toMatch(
      new RegExp(`12:00.*按 App 停充.*→.*12:10.*${t("webui.log.close.unplug")}`),
    );
    expect(sessions[0]!.badges).toEqual([
      t("webui.log.outcome.unplugged"),
      t("webui.log.badge.stopped"),
      t("webui.log.badge.app_stop"),
      t("webui.log.badge.unplug_clear"),
    ]);
  });

  it("does not treat threshold hint as stop/resume", () => {
    const entries = parseLogText(
      "2026-08-26_09:00:00 [WARN] 电量阈值已纠正 100/95 → 停充100% 恢复95%\n",
    );
    const sessions = groupLogSessions(entries);
    expect(sessions).toHaveLength(1);
    expect(sessions[0]!.id).toBe("orphan");
  });
});

describe("formatSessionTitle", () => {
  it("builds open and closed titles", () => {
    const open = parseLogText("2026-08-26_10:01:00 [INFO] 电量80 停止充电 [/sys/x]");
    expect(formatSessionTitle(open, true)).toMatch(
      new RegExp(`10:01.*停止充电.*${t("webui.log.outcome.ongoing")}`),
    );
    const closed = parseLogText(
      [
        "2026-08-26_10:01:00 [INFO] 电量80 停止充电 [/sys/x]",
        "2026-08-26_10:05:00 [INFO] 电量75 恢复充电 [/sys/x]",
      ].join("\n"),
    );
    expect(formatSessionTitle(closed, false)).toMatch(
      new RegExp(`10:01.*→.*10:05 ${t("webui.log.close.resume")}`),
    );
  });
});

describe("deriveSessionBadges", () => {
  it("keeps primary names and adds event tags", () => {
    const temp = groupLogSessions(
      parseLogText(
        [
          "2026-08-26_10:01:00 [INFO] 电量80 触发温度停充：停止充电 温度45 [/sys/x]",
          "2026-08-26_10:05:00 [INFO] 电量80 触发温度停充：恢复充电 温度38 [/sys/x]",
        ].join("\n"),
      ),
    )[0]!;
    expect(deriveSessionBadges(temp)).toEqual([
      t("webui.log.outcome.resumed"),
      t("webui.log.badge.stopped"),
      t("webui.log.badge.thermal_stop"),
      t("webui.log.badge.thermal_resume"),
    ]);

    const forced = groupLogSessions(
      parseLogText(
        [
          "2026-08-26_10:01:00 [INFO] 电量80 触发温度停充：停止充电 温度45 [/sys/x]",
          "2026-08-26_10:05:00 [INFO] 电量14 已低于安全线 15%，忽略温度停充/应用停充，强制恢复充电",
        ].join("\n"),
      ),
    )[0]!;
    expect(deriveSessionBadges(forced)).toEqual([
      t("webui.log.outcome.resumed"),
      t("webui.log.badge.stopped"),
      t("webui.log.badge.thermal_stop"),
      t("webui.log.badge.force_resume"),
    ]);
  });

  it("still recognizes legacy temperature-stop log text", () => {
    const legacy = groupLogSessions(
      parseLogText(
        ["2026-08-26_10:01:00 [INFO] 电量80 触发开关温控：停止充电 温度45 [/sys/x]"].join(
          "\n",
        ),
      ),
    )[0]!;
    expect(deriveSessionBadges(legacy)).toContain(t("webui.log.badge.thermal_stop"));
  });
});

describe("filterLogSessions", () => {
  it("keeps Info boundaries as matches when filtering Info", () => {
    const entries = parseLogText(
      [
        "2026-08-26_10:01:00 [INFO] 电量80 停止充电 [/sys/x]",
        "2026-08-26_10:01:03 [WARN] drift",
        "2026-08-26_10:05:00 [INFO] 电量75 恢复充电 [/sys/x]",
      ].join("\n"),
    );
    const sessions = filterLogSessions(groupLogSessions(entries), LogLevel.Info);
    expect(sessions).toHaveLength(1);
    expect(
      sessions[0]!.entries.every((e) => e.level === LogLevel.Info || e.context),
    ).toBe(true);
  });
});

describe("qsc_event markers", () => {
  it("groups English lines by qsc_event markers", () => {
    const entries = parseLogText(
      [
        "2026-08-26_10:01:00 [INFO] Battery level 80: charging stopped [/sys/x] qsc_event=stop_level",
        "2026-08-26_10:05:00 [INFO] Battery level 75: charging resumed [/sys/x] qsc_event=resume",
      ].join("\n"),
    );
    const sessions = groupLogSessions(entries);
    expect(sessions).toHaveLength(1);
    expect(sessions[0]!.outcome).toBe("resumed");
    expect(sessions[0]!.badges).toEqual([
      t("webui.log.outcome.resumed"),
      t("webui.log.badge.stopped"),
      t("webui.log.badge.level_stop"),
    ]);
  });

  it("prefers qsc_event over mismatched phrase language", () => {
    const entries = parseLogText(
      "2026-08-26_12:00:00 [INFO] hello world qsc_event=stop_app\n2026-08-26_12:10:00 [INFO] bye qsc_event=unplug_clear\n",
    );
    const sessions = groupLogSessions(entries);
    expect(sessions).toHaveLength(1);
    expect(sessions[0]!.outcome).toBe("unplugged");
    expect(sessions[0]!.badges).toContain(t("webui.log.badge.app_stop"));
    expect(sessions[0]!.badges).toContain(t("webui.log.badge.unplug_clear"));
  });
});
