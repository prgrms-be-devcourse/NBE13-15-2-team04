import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { logout as apiLogout, reissue } from '../api/client.ts'
import { KAKAO_LOGIN_URL, usersApi } from '../api/endpoints.ts'
import type { User } from '../api/types.ts'
import { AuthContext, rememberReturnTo, type AuthState } from './auth-context.ts'

export default function AuthProvider({ children }: { children: ReactNode }) {
  const [ready, setReady] = useState(false)
  const [user, setUser] = useState<User | null>(null)
  const [libraryVersion, setLibraryVersion] = useState(0)

  // 새로고침하면 메모리의 액세스 토큰이 사라지므로, 리프레시 쿠키로 다시 받아 로그인 상태를 되살린다.
  // /login/success 로 돌아왔을 때도 같은 과정으로 로그인이 끝난다.
  useEffect(() => {
    let ignore = false
    reissue()
      .then((ok) => (ok ? usersApi.me() : null))
      .then((me) => {
        if (!ignore) setUser(me)
      })
      .catch(() => {
        if (!ignore) setUser(null)
      })
      .finally(() => {
        if (!ignore) setReady(true)
      })
    return () => {
      ignore = true
    }
  }, [])

  const login = useCallback((returnTo?: string) => {
    rememberReturnTo(returnTo ?? window.location.pathname + window.location.search)
    window.location.href = KAKAO_LOGIN_URL
  }, [])

  const logout = useCallback(async () => {
    await apiLogout().catch(() => undefined)
    setUser(null)
  }, [])

  const refreshLibrary = useCallback(() => setLibraryVersion((v) => v + 1), [])

  const value = useMemo<AuthState>(
    () => ({ ready, user, setUser, login, logout, libraryVersion, refreshLibrary }),
    [ready, user, login, logout, libraryVersion, refreshLibrary],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
