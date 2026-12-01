import type { ErrorResponse, TokenResponse } from './types.ts'

// 백엔드 API 호출 공통 함수.
// - 액세스 토큰은 메모리에만 둔다 (localStorage 에 두면 XSS 때 탈취될 수 있다).
// - 리프레시 토큰은 HttpOnly 쿠키라 JS 가 다루지 않는다. 브라우저가 /api/v1/auth 요청에 알아서 붙인다.

let accessToken: string | null = null

export function setAccessToken(token: string | null): void {
  accessToken = token
}

export function getAccessToken(): string | null {
  return accessToken
}

export class ApiError extends Error {
  readonly status: number
  readonly code?: string

  constructor(status: number, body: Partial<ErrorResponse> | null) {
    super(body?.message ?? `HTTP ${status}`)
    this.status = status
    this.code = body?.code
  }
}

type Method = 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE'

interface RequestOptions {
  // false 면 Authorization 헤더를 붙이지 않는다 (공개 API, 재발급·로그아웃).
  auth?: boolean
}

async function request<T>(method: Method, path: string, body?: unknown, { auth = true }: RequestOptions = {}): Promise<T> {
  const headers: Record<string, string> = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (auth && accessToken) headers.Authorization = `Bearer ${accessToken}`

  const res = await fetch(path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
    credentials: 'include',
  })

  if (res.status === 204) return undefined as T
  const data: unknown = await res.json().catch(() => null)
  if (!res.ok) throw new ApiError(res.status, data as Partial<ErrorResponse> | null)
  return data as T
}

// 리프레시 쿠키로 액세스 토큰을 다시 받는다. 실패하면 로그인되지 않은 상태로 본다.
export async function reissue(): Promise<boolean> {
  try {
    const data = await request<TokenResponse>('POST', '/api/v1/auth/reissue', undefined, { auth: false })
    setAccessToken(data.accessToken)
    return true
  } catch {
    setAccessToken(null)
    return false
  }
}

export async function logout(): Promise<void> {
  await request<void>('POST', '/api/v1/auth/logout', undefined, { auth: false })
  setAccessToken(null)
}

export const api = {
  get: <T>(path: string, options?: RequestOptions) => request<T>('GET', path, undefined, options),
  post: <T>(path: string, body?: unknown, options?: RequestOptions) => request<T>('POST', path, body, options),
  patch: <T>(path: string, body?: unknown, options?: RequestOptions) => request<T>('PATCH', path, body, options),
  put: <T>(path: string, body?: unknown, options?: RequestOptions) => request<T>('PUT', path, body, options),
  delete: <T>(path: string, options?: RequestOptions) => request<T>('DELETE', path, undefined, options),
}
