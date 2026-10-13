import type { ApiErrorBody } from './types'

const BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.replace(/\/$/, '') ?? ''

export class ApiError extends Error {
  status: number
  code: string
  fields: Record<string, string>
  /** The whole `error` object, for codes that carry extra data (e.g. `price_changed` carries `quote`). */
  detail: ApiErrorBody['error'] | null

  constructor(status: number, body: ApiErrorBody | null) {
    super(body?.error.message ?? (status >= 500 ? 'Something went wrong on our side. Please try again.' : `Request failed (${status})`))
    this.status = status
    this.code = body?.error.code ?? (status === 401 ? 'unauthenticated' : 'unknown')
    this.fields = body?.error.fields ?? {}
    this.detail = body?.error ?? null
  }
}

/** Fired on any 401 so the session layer can drop the cached user and ask to sign in. */
export const UNAUTHENTICATED_EVENT = 'roam:unauthenticated'

type Method = 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE'
type Query = Record<string, string | number | undefined | null>

async function send<T>(method: Method, path: string, init: { body?: BodyInit; headers?: HeadersInit }, query?: Query): Promise<T> {
  const url = new URL(`${BASE}/api${path}`, window.location.origin)
  for (const [k, v] of Object.entries(query ?? {})) if (v !== undefined && v !== null && v !== '') url.searchParams.set(k, String(v))

  let res: Response
  try {
    res = await fetch(url, { method, credentials: 'include', ...init })
  } catch {
    throw new ApiError(0, { error: { code: 'network', message: 'We can’t reach the server. Check your connection and try again.' } })
  }

  if (!res.ok) {
    let parsed: ApiErrorBody | null = null
    try {
      parsed = (await res.json()) as ApiErrorBody
    } catch {
      /* non-JSON error body */
    }
    if (res.status === 401) window.dispatchEvent(new CustomEvent(UNAUTHENTICATED_EVENT))
    throw new ApiError(res.status, parsed)
  }
  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}

export function api<T>(method: Method, path: string, body?: unknown, query?: Query): Promise<T> {
  return send<T>(method, path, body === undefined ? {} : { body: JSON.stringify(body), headers: { 'Content-Type': 'application/json' } }, query)
}

/** multipart/form-data upload; the browser sets the boundary header itself. */
export function apiForm<T>(method: Method, path: string, form: FormData): Promise<T> {
  return send<T>(method, path, { body: form })
}
