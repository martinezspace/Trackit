import { fileURLToPath } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  server: {
    proxy: {
      // Until there's a gateway and a login, every request goes to the local service as the same test user
      '/api/investments': {
        target: 'http://localhost:8080',
        rewrite: (path) => path.replace('/api/investments', ''),
        headers: { 'X-User-Id': '00000000-0000-0000-0000-000000000001' },
      },
      '/api/banking': {
        target: 'http://localhost:8081',
        rewrite: (path) => path.replace('/api/banking', ''),
        headers: { 'X-User-Id': '00000000-0000-0000-0000-000000000001' },
      },
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: './src/test/setup.ts',
  },
})
