import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// With VITE_USE_MOCKS=false in dev, /api is proxied to the backend team's server.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { '/api': process.env.API_PROXY_TARGET ?? 'http://localhost:8080' },
  },
})
