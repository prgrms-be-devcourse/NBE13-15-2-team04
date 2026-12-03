import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ApiError, errorMessage, isApiError } from '../api/client.ts'
import { collabApi } from '../api/endpoints.ts'
import { useAuth } from '../auth/auth-context.ts'
import Cover from '../components/Cover.tsx'
import Icon from '../components/Icon.tsx'
import { formatDateTime } from '../lib/format.ts'
import { useAsync } from '../lib/useAsync.ts'

// 초대 링크로 들어온 화면 (/invite/:token). 초대 정보 조회와 수락 모두 로그인이 필요하다.
export default function InvitePage() {
  const token = useParams().token ?? ''
  const { ready, user, login, refreshLibrary } = useAuth()
  const info = useAsync(() => (ready && user ? collabApi.inviteInfo(token) : new Promise<never>(() => {})), [token, ready, user?.userId])
  const [state, setState] = useState<'pending' | 'accepting' | 'done' | 'already'>('pending')
  const [error, setError] = useState<string | null>(null)

  if (ready && !user) {
    return (
      <div className="empty-state">
        <Icon name="music" size={48} strokeWidth={1.8} />
        <h1 className="h2">플레이리스트에 초대받았어요</h1>
        <p className="sub">로그인하면 누가 어떤 플레이리스트에 초대했는지 볼 수 있어요.</p>
        <button type="button" className="btn kakao" onClick={() => login()}>
          <Icon name="kakao" />
          카카오로 로그인
        </button>
      </div>
    )
  }

  if (info.error) {
    const gone = isApiError(info.error, 'INVITE_EXPIRED') || (info.error instanceof ApiError && info.error.status === 404)
    return (
      <div className="empty-state">
        <Icon name="linkOff" size={56} strokeWidth={1.6} />
        <h1 className="h2">{gone ? '더 이상 쓸 수 없는 초대 링크예요' : '초대 정보를 불러오지 못했어요'}</h1>
        <p className="sub">
          {gone ? '플레이리스트 주인이 링크를 다시 만들었거나 기한이 지났어요. 새 링크를 받아 주세요.' : errorMessage(info.error)}
        </p>
        <Link to="/" className="btn light">
          홈으로
        </Link>
      </div>
    )
  }
  if (!info.data) return <p className="page sub">불러오는 중…</p>

  const invite = info.data

  async function accept() {
    setState('accepting')
    setError(null)
    try {
      await collabApi.accept(token)
      setState('done')
      refreshLibrary()
    } catch (e) {
      if (isApiError(e, 'ALREADY_COLLABORATOR')) setState('already')
      else {
        setError(errorMessage(e))
        setState('pending')
      }
    }
  }

  const joined = state === 'done' || state === 'already'

  return (
    <div className="empty-state">
      <Cover id={invite.playlistId} size={200} />
      <div className="stack gap-10">
        <span className="sub small strong">{joined ? '참여 완료' : '플레이리스트 초대'}</span>
        <h1 className="h-display">{invite.title}</h1>
        <p className="sub pre-line">
          {state === 'done' && '이제 곡을 추가하고 순서를 바꿀 수 있어요.\n내 라이브러리의 참여 중 탭에서도 찾을 수 있어요.'}
          {state === 'already' && '이미 이 플레이리스트의 편집자예요.'}
          {!joined &&
            `${invite.ownerNickname} 님이 함께 편집하자고 초대했어요.\n참여하면 곡을 추가·삭제하고 순서를 바꿀 수 있어요.`}
        </p>
        {!joined && <p className="sub xsmall">{formatDateTime(invite.expiresAt)}까지 유효한 링크예요.</p>}
      </div>
      {error && <p className="error-text">{error}</p>}
      {joined ? (
        <Link to={`/playlists/${invite.playlistId}`} className="btn light">
          플레이리스트로 가기
        </Link>
      ) : (
        <div className="row gap-12 wrap center">
          <Link to="/" className="btn outline">
            다음에 할게요
          </Link>
          <button type="button" className="btn primary" onClick={accept} disabled={state === 'accepting'}>
            편집자로 참여하기
          </button>
        </div>
      )}
    </div>
  )
}
