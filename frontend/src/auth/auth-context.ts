import { createContext, useContext } from 'react'
import type { User } from '../api/types.ts'

export interface AuthState {
  // 앱을 열 때 리프레시 쿠키로 로그인 상태를 확인하는 동안 false
  ready: boolean
  user: User | null
  setUser: (user: User | null) => void
  // 카카오 로그인 페이지로 보낸다. 로그인 뒤에 돌아올 경로를 함께 기억한다.
  login: (returnTo?: string) => void
  logout: () => Promise<void>
  // 사이드바의 내 플레이리스트 목록을 다시 불러오게 하는 값. 만들기·삭제·참여 뒤에 올린다.
  libraryVersion: number
  refreshLibrary: () => void
}

export const AuthContext = createContext<AuthState | null>(null)

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('AuthProvider 안에서만 쓸 수 있어요.')
  return ctx
}

const RETURN_KEY = 'ppl.returnTo'

export function rememberReturnTo(path: string): void {
  try {
    sessionStorage.setItem(RETURN_KEY, path)
  } catch {
    // 저장소를 못 쓰면 로그인 뒤 홈으로 간다.
  }
}

export function takeReturnTo(): string {
  try {
    const path = sessionStorage.getItem(RETURN_KEY)
    sessionStorage.removeItem(RETURN_KEY)
    // 우리 앱 안의 경로만 허용한다 (//evil.com 같은 주소로 보내지 않도록).
    if (path && path.startsWith('/') && !path.startsWith('//')) return path
  } catch {
    // 무시
  }
  return '/'
}
