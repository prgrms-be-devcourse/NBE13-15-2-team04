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

// 화면에 보여 줄 에러 문구. 서버 메시지가 없으면 기본 문구를 쓴다.
export function errorMessage(e: unknown, fallback = '문제가 생겼어요. 잠시 후 다시 시도해 주세요.'): string {
  if (e instanceof ApiError) return e.message || fallback
  return fallback
}

export function isApiError(e: unknown, code: string): boolean {
  return e instanceof ApiError && e.code === code
}

type Method = 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE'

interface RequestOptions {
  // false 면 Authorization 헤더를 붙이지 않고, 401 이어도 재발급을 시도하지 않는다 (재발급·로그아웃).
  auth?: boolean
}

async function send<T>(method: Method, path: string, body: unknown, auth: boolean): Promise<T> {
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

async function request<T>(method: Method, path: string, body?: unknown, { auth = true }: RequestOptions = {}): Promise<T> {
  try {
    return await send<T>(method, path, body, auth)
  } catch (e) {
    // 액세스 토큰이 만료됐으면 한 번만 재발급하고 다시 보낸다.
    if (auth && accessToken && e instanceof ApiError && e.status === 401 && (await reissue())) {
      return send<T>(method, path, body, auth)
    }
    throw e
  }
}

// 재발급은 동시에 한 번만 보낸다. 리프레시 토큰은 쓸 때마다 교체되므로,
// 두 요청이 같은 토큰으로 동시에 재발급하면 뒤의 요청은 이미 폐기된 토큰을 쓰게 된다.
let reissuing: Promise<boolean> | null = null

// 리프레시 쿠키로 액세스 토큰을 다시 받는다. 실패하면 로그인되지 않은 상태로 본다.
export function reissue(): Promise<boolean> {
  reissuing ??= send<TokenResponse>('POST', '/api/v1/auth/reissue', undefined, false)
    .then((data) => {
      setAccessToken(data.accessToken)
      return true
    })
    .catch(() => {
      setAccessToken(null)
      return false
    })
    .finally(() => {
      reissuing = null
    })
  return reissuing
}

export async function logout(): Promise<void> {
  try {
    await send<void>('POST', '/api/v1/auth/logout', undefined, false)
  } finally {
    setAccessToken(null)
  }
}

export const api = {
  get: <T>(path: string, options?: RequestOptions) => request<T>('GET', path, undefined, options),
  post: <T>(path: string, body?: unknown, options?: RequestOptions) => request<T>('POST', path, body, options),
  patch: <T>(path: string, body?: unknown, options?: RequestOptions) => request<T>('PATCH', path, body, options),
  put: <T>(path: string, body?: unknown, options?: RequestOptions) => request<T>('PUT', path, body, options),
  delete: <T>(path: string, options?: RequestOptions) => request<T>('DELETE', path, undefined, options),
}
