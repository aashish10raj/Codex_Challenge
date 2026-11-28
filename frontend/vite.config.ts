import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', '')
  return {
    plugins: [{
      name: 'bankguard-document-csp',
      transformIndexHtml(html, context) {
        const csp = context.server
          ? "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; connect-src 'self' ws:; object-src 'none'; base-uri 'none'; form-action 'self'"
          : "default-src 'self'; script-src 'self'; style-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none'; form-action 'self'";
        return html.replace('__BANKGUARD_DOCUMENT_CSP__', csp)
      },
    }],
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
