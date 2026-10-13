import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.tsx'

async function enableMocks() {
  const { handlers } = await import('./mocks/handlers')
  try {
    const { worker } = await import('./mocks/browser')
    await worker.start({ onUnhandledRequest: 'bypass', quiet: true })
  } catch {
    // Some embedded browsers block service workers. Answer /api/* in-page with the same handlers instead.
    const { getResponse } = await import('msw')
    const realFetch = window.fetch.bind(window)
    window.fetch = async (input, init) => {
      const req = new Request(input, init)
      if (new URL(req.url).pathname.startsWith('/api/')) {
        const res = await getResponse(handlers, req)
        if (res) return res
      }
      return realFetch(input, init)
    }
    console.info('[mocks] service worker unavailable, using in-page fetch mocks')
  }
}

async function start() {
  // Until the backend is ready, /api/* is answered by the mock contract in src/mocks.
  if (import.meta.env.VITE_USE_MOCKS === 'true') await enableMocks()
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <App />
    </StrictMode>,
  )
}

start()
