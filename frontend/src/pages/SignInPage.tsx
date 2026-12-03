import { Link, Navigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/auth-context.ts'
import Icon from '../components/Icon.tsx'

// 로그인 화면 (/signin). 백엔드가 로그인 실패 때 보내는 /login/fail?code=... 도 이 화면을 쓴다.
export default function SignInPage() {
  const { ready, user, login } = useAuth()
  const [params] = useSearchParams()
  const failed = params.has('code')

  if (ready && user && !failed) return <Navigate to="/" replace />

  return (
    <div className="empty-state">
      <span className="logo-mark lg">
        <Icon name="music" size={30} strokeWidth={2.4} />
      </span>
      <div className="stack gap-10">
        <h1 className="h-display">PPL에 로그인</h1>
        <p className="sub">
          플레이리스트를 만들고, 친구를 초대해
          <br />
          함께 편집해 보세요.
        </p>
      </div>
      {failed && (
        <p className="alert" role="alert">
          <Icon name="alert" />
          로그인하지 못했어요. 다시 시도해 주세요.
        </p>
      )}
      {/* returnTo 는 이 화면을 열기 전에 기억해 둔 경로를 그대로 쓴다. 없으면 홈으로 */}
      <button type="button" className="btn kakao wide" onClick={() => login('/')}>
        <Icon name="kakao" />
        카카오로 시작하기
      </button>
      <Link to="/" className="sub strong small">
        로그인 없이 둘러보기
      </Link>
    </div>
  )
}
