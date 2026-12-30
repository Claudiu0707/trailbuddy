const TOKEN_KEY = 'trailbuddy.token'

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly fields: Record<string, string>

  constructor(status: number, code: string, message: string, fields: Record<string, string> = {}) {
    super(message)
    this.status = status
    this.code = code
    this.fields = fields
  }
}

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
}

let onSessionExpired: () => void = () => {}
export function setSessionExpiredHandler(handler: () => void) {
  onSessionExpired = handler
}

type Query = Record<string, string | number | boolean | null | undefined | string[]>

async function request<T>(method: string, path: string, body?: unknown, query?: Query): Promise<T> {
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(query ?? {})) {
    if (value !== undefined && value !== null && value !== '' && !(Array.isArray(value) && value.length === 0)) {
      params.set(key, String(value))
    }
  }
  const token = tokenStore.get()
  const isForm = body instanceof FormData
  let response: Response
  try {
    response = await fetch(`/api/v1${path}${params.size ? `?${params}` : ''}`, {
      method,
      headers: {
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(body !== undefined && !isForm ? { 'Content-Type': 'application/json' } : {}),
      },
      body: body === undefined ? undefined : isForm ? body : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, 'NETWORK', 'The server cannot be reached. Check your connection and try again.')
  }
  const text = await response.text()
  if (response.ok) {
    return (text ? JSON.parse(text) : undefined) as T
  }
  if (response.status === 401 && token && path !== '/auth/login') {
    tokenStore.clear()
    onSessionExpired()
  }
  let problem: { code?: string; detail?: string; errors?: Record<string, string> } = {}
  try {
    problem = JSON.parse(text)
  } catch {
    // Not a problem document, e.g. a proxy error page.
  }
  throw new ApiError(response.status, problem.code ?? 'ERROR',
    problem.detail ?? 'Something went wrong. Please try again.', problem.errors)
}

export const api = {
  get: <T>(path: string, query?: Query) => request<T>('GET', path, undefined, query),
  post: <T = void>(path: string, body?: unknown) => request<T>('POST', path, body),
  put: <T = void>(path: string, body: unknown) => request<T>('PUT', path, body),
  patch: <T = void>(path: string, body: unknown) => request<T>('PATCH', path, body),
  delete: <T = void>(path: string) => request<T>('DELETE', path),
}

export async function uploadImage(file: File): Promise<string> {
  const form = new FormData()
  form.append('file', file)
  return (await api.post<{ url: string }>('/media/images', form)).url
}
