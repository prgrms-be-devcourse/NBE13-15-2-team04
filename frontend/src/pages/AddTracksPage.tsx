import { useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { errorMessage, isApiError } from '../api/client.ts'
import { playlistsApi, tracksApi } from '../api/endpoints.ts'
import type { TrackSearchResult } from '../api/types.ts'
import { useAuth } from '../auth/auth-context.ts'
import Icon from '../components/Icon.tsx'
import { useAsync } from '../lib/useAsync.ts'
import { usePlayer, type PreviewTrack } from '../player/player-context.ts'

type Status = 'idle' | 'loading' | 'results' | 'empty' | 'error'
type AddState = 'adding' | 'added' | 'exists' | 'failed'

function toPreview(r: TrackSearchResult): PreviewTrack {
  return { key: `s-${r.externalId}`, title: r.title, artist: r.artist, imageUrl: r.imageUrl, previewUrl: r.previewUrl }
}

// 곡 검색과 추가. iTunes 호출 횟수 제한이 있어서 글자를 칠 때마다가 아니라 검색 버튼(엔터)으로만 검색한다.
export default function AddTracksPage() {
  const id = Number(useParams().playlistId)
  const { ready, user, login } = useAuth()
  const { current, play } = usePlayer()
  const playlist = useAsync(() => (ready ? playlistsApi.detail(id) : new Promise<never>(() => {})), [id, ready, user?.userId])

  const [query, setQuery] = useState('')
  const [lastQuery, setLastQuery] = useState('')
  const [status, setStatus] = useState<Status>('idle')
  const [results, setResults] = useState<TrackSearchResult[]>([])
  const [errorText, setErrorText] = useState('')
  const [added, setAdded] = useState<Record<number, AddState>>({})

  async function search(e?: FormEvent) {
    e?.preventDefault()
    const q = query.trim()
    if (!q || status === 'loading') return
    setStatus('loading')
    setLastQuery(q)
    try {
      const list = await tracksApi.search(q)
      setResults(list)
      setStatus(list.length > 0 ? 'results' : 'empty')
    } catch (err) {
      setErrorText(
        isApiError(err, 'EXTERNAL_API_ERROR')
          ? '음악 검색 서비스가 잠시 응답하지 않아요. 잠시 후 다시 검색해 주세요.'
          : errorMessage(err),
      )
      setStatus('error')
    }
  }

  async function add(r: TrackSearchResult) {
    setAdded((prev) => ({ ...prev, [r.externalId]: 'adding' }))
    try {
      await tracksApi.add(id, r.externalId)
      setAdded((prev) => ({ ...prev, [r.externalId]: 'added' }))
    } catch (err) {
      const state = isApiError(err, 'TRACK_ALREADY_IN_PLAYLIST') ? 'exists' : 'failed'
      setAdded((prev) => ({ ...prev, [r.externalId]: state }))
    }
  }

  if (ready && !user) {
    return (
      <div className="empty-state">
        <h1 className="h2">로그인하고 곡을 추가해 보세요</h1>
        <button type="button" className="btn light" onClick={() => login()}>
          로그인
        </button>
      </div>
    )
  }
  if (playlist.data && playlist.data.myRole === 'VIEWER') {
    return (
      <div className="empty-state">
        <h1 className="h2">이 플레이리스트를 편집할 권한이 없어요</h1>
        <p className="sub">만든 사람에게 초대 링크를 받으면 곡을 추가할 수 있어요.</p>
        <Link to={`/playlists/${id}`} className="btn light">
          플레이리스트로 가기
        </Link>
      </div>
    )
  }

  const addedCount = Object.values(added).filter((s) => s === 'added').length
  const queue = results.map(toPreview)

  return (
    <div className="page stack gap-24">
      <Link to={`/playlists/${id}`} className="back-link">
        <Icon name="chevronLeft" size={18} strokeWidth={2.2} />
        {playlist.data ? `${playlist.data.title}로 돌아가기` : '플레이리스트로 돌아가기'}
      </Link>

      <div className="stack gap-6">
        <h1 className="h1">곡 추가</h1>
        <p className="sub">고른 곡은 플레이리스트 맨 끝에 들어가요. 추가한 사람으로 내 이름이 남아요.</p>
      </div>

      <div className="stack gap-8">
        <form role="search" className="search-form" onSubmit={search}>
          <div className="search-box">
            <label htmlFor="q" className="sr-only">
              곡 또는 아티스트 검색
            </label>
            <Icon name="search" />
            <input
              id="q"
              type="search"
              className="input pill"
              placeholder="어떤 곡을 넣고 싶나요?"
              value={query}
              maxLength={50}
              onChange={(e) => setQuery(e.target.value)}
            />
          </div>
          <button type="submit" className="btn light" disabled={status === 'loading' || !query.trim()}>
            {status === 'loading' ? '검색 중…' : '검색'}
          </button>
        </form>
        <p className="sub xsmall pad-x-20">검색 버튼이나 엔터를 눌러야 검색해요. 곡 제목, 가수, 앨범 이름으로 찾을 수 있어요.</p>
      </div>

      {status === 'results' && (
        <section aria-label="검색 결과" className="stack gap-8">
          <div className="row between baseline">
            <h2 className="h3">검색 결과</h2>
            <span className="sub small">
              {results.length}곡{addedCount > 0 && ` · ${addedCount}곡 추가함`}
            </span>
          </div>
          <ul className="stack">
            {results.map((r) => {
              const state = added[r.externalId]
              const isCurrent = current?.key === `s-${r.externalId}`
              return (
                <li key={r.externalId} className={`result-row ${isCurrent ? 'current' : ''}`}>
                  <button
                    type="button"
                    className="result-art"
                    aria-label={`${r.title} 미리듣기`}
                    disabled={!r.previewUrl}
                    onClick={() => play(toPreview(r), queue)}
                    style={r.imageUrl ? { backgroundImage: `url(${r.imageUrl})` } : undefined}
                  >
                    {r.previewUrl && <Icon name="play" size={18} />}
                  </button>
                  <span className="stack min0 grow-2">
                    <span className="ellipsis track-title">{r.title}</span>
                    <span className="ellipsis sub small">{r.artist}</span>
                  </span>
                  <span className="ellipsis sub grow-1 hide-sm">{r.album}</span>
                  <AddButton state={state} onClick={() => add(r)} />
                </li>
              )
            })}
          </ul>
        </section>
      )}

      {status === 'empty' && (
        <div className="empty-state small-pad">
          <Icon name="search" size={48} strokeWidth={1.8} />
          <h2 className="h3">‘{lastQuery}’에 맞는 곡이 없어요</h2>
          <p className="sub">띄어쓰기를 바꾸거나 가수 이름으로 검색해 보세요.</p>
        </div>
      )}

      {status === 'error' && (
        <div className="empty-state small-pad boxed" role="alert">
          <span className="warn">
            <Icon name="clock" size={48} strokeWidth={1.8} />
          </span>
          <h2 className="h3">지금은 곡을 검색할 수 없어요</h2>
          <p className="sub">{errorText}</p>
          <button type="button" className="btn outline" onClick={() => search()}>
            다시 검색
          </button>
        </div>
      )}
    </div>
  )
}

function AddButton({ state, onClick }: { state?: AddState; onClick: () => void }) {
  if (state === 'added') {
    return (
      <span className="btn primary xs" role="status">
        추가됨
      </span>
    )
  }
  if (state === 'exists') return <span className="sub small nowrap">이미 담긴 곡</span>
  return (
    <button type="button" className="btn outline xs" onClick={onClick} disabled={state === 'adding'}>
      {state === 'adding' ? '추가 중…' : state === 'failed' ? '다시 추가' : '추가'}
    </button>
  )
}
