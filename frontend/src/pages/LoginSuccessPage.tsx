import { useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import { takeReturnTo, useAuth } from '../auth/auth-context.ts'

// 카카오 로그인 성공 뒤 백엔드가 보내는 화면 (/login/success).
// 이때는 리프레시 쿠키만 있으므로, AuthProvider 가 앱을 열 때 재발급으로 액세스 토큰을 받는 것을 기다렸다가 이동한다.
export default function LoginSuccessPage() {
  const { ready, user } = useAuth()
  const navigate = useNavigate()

  useEffect(() => {
    if (!ready) return
    navigate(user ? takeReturnTo() : '/login/fail?code=OAUTH_LOGIN_FAILED', { replace: true })
  }, [ready, user, navigate])

  return <p className="page sub">로그인하는 중…</p>
}
