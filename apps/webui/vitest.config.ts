import { defineConfig } from "vitest/config";
import { resolve, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const root = dirname(fileURLToPath(import.meta.url));
const repoRoot = resolve(root, "../..");

export default defineConfig({
  root,
  resolve: {
    alias: {
      "@": resolve(root, "src"),
      "@i18n": resolve(repoRoot, "i18n"),
    },
  },
  test: {
    name: "webui",
    environment: "node",
    dir: resolve(root, "test"),
    include: ["unit/**/*.{test,spec}.ts"],
    reporters: ["default"],
  },
});
