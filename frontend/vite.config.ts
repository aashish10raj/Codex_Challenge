import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', '')
  return {
    esbuild: { jsx: 'automatic' },
    server: {
      proxy: {
        '/api': {
          target: env.BANKGUARD_PROXY_TARGET || 'http://localhost:8080',
          rewrite: (path) => path.replace(/^\/api/, ''),
        },
      },
    },
  }
})
