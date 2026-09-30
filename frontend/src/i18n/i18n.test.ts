import { describe, expect, it } from "vitest";
import en from "./en.json";
import es from "./es.json";
import { detectLanguage } from "./index";

function flattenKeys(value: unknown, prefix = ""): string[] {
  if (typeof value !== "object" || value === null) return [prefix];
  return Object.entries(value).flatMap(([key, child]) =>
    flattenKeys(child, prefix ? `${prefix}.${key}` : key),
  );
}

describe("i18n", () => {
  it("en and es have exactly the same keys", () => {
    expect(flattenKeys(es).sort()).toEqual(flattenKeys(en).sort());
  });

  it("has no empty translations", () => {
    for (const [lang, messages] of Object.entries({ en, es })) {
      const empty = flattenKeys(messages).filter((key) => {
        const text = key
          .split(".")
          .reduce<unknown>((node, part) => (node as Record<string, unknown>)[part], messages);
        return typeof text !== "string" || text.trim() === "";
      });
      expect(empty, lang).toEqual([]);
    }
  });

  it("detects the initial language", () => {
    expect(detectLanguage("es", "en-US")).toBe("es");
    expect(detectLanguage(null, "es-ES")).toBe("es");
    expect(detectLanguage(null, "fr-FR")).toBe("en");
    expect(detectLanguage("de", undefined)).toBe("en");
  });
});
