import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: './e2e',
  outputDir: 'test-results',
  workers: 1,
  reporter: 'list',
  use: { baseURL: 'http://127.0.0.1:14173', browserName: 'chromium' },
  webServer: {
    command: 'npm run dev -- --host 127.0.0.1 --port 14173 --strictPort',
    url: 'http://127.0.0.1:14173',
    reuseExistingServer: false,
  },
})
