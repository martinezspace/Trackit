import { fileURLToPath } from "node:url";
import tailwindcss from "@tailwindcss/vite";
import react from "@vitejs/plugin-react";
import type { ProxyOptions } from "vite";
import { defineConfig } from "vitest/config";

// You, unless Settings, "Test user" chose one of the made-up people, which it keeps in this cookie
const you = "00000000-0000-0000-0000-000000000001";
const userOf = (cookie = "") =>
  /(?:^|;\s*)trackit-dev-user=([0-9a-f-]{36})/.exec(cookie)?.[1] ?? you;

const service = (port: number, prefix: string): ProxyOptions => ({
  target: `http://localhost:${port}`,
  rewrite: (path) => path.replace(prefix, ""),
  configure: (proxy) => {
    proxy.on("proxyReq", (request, incoming) =>
      request.setHeader("X-User-Id", userOf(incoming.headers.cookie)),
    );
  },
});

export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: { "@": fileURLToPath(new URL("./src", import.meta.url)) },
  },
  server: {
    // Until there's a gateway and a login, every request goes to the local services as a test user
    proxy: {
      "/api/investments": service(8080, "/api/investments"),
      "/api/banking": service(8081, "/api/banking"),
      "/api/social": service(8083, "/api/social"),
    },
  },
  test: {
    environment: "jsdom",
    setupFiles: "./src/test/setup.ts",
  },
});
