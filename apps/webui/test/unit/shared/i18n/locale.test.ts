import { describe, expect, it } from "vitest";
import { normalizeLocale } from "@/shared/i18n/locale";

describe("normalizeLocale: 仅中文走 zh-CN，其余统一回退 en-US", () => {
  it("中文系统（含繁体、下划线写法）归为 zh-CN", () => {
    expect(normalizeLocale("zh-CN")).toBe("zh-CN");
    expect(normalizeLocale("zh_TW")).toBe("zh-CN");
    expect(normalizeLocale("zh-Hant-HK")).toBe("zh-CN");
  });

  it("英文与其他语言都回退 en-US", () => {
    expect(normalizeLocale("en-US")).toBe("en-US");
    expect(normalizeLocale("ja-JP")).toBe("en-US");
    expect(normalizeLocale("fr")).toBe("en-US");
  });

  it("空值与未知输入回退 en-US", () => {
    expect(normalizeLocale("")).toBe("en-US");
    expect(normalizeLocale(undefined)).toBe("en-US");
    expect(normalizeLocale(null)).toBe("en-US");
  });
});
