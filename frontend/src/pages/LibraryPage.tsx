import { Link, useNavigate, useParams } from 'react-router-dom'
import { errorMessage } from '../api/client.ts'
import { librariesApi } from '../api/endpoints.ts'
import { useAuth } from '../auth/auth-context.ts'
import Icon from '../components/Icon.tsx'
import PlaylistCard from '../components/PlaylistCard.tsx'
import { useAsync } from '../lib/useAsync.ts'

// 내 보관함 (GET /api/v1/libraries, /libraries/{id}/playlists)
export default function LibraryPage() {
  const { ready, user, login } = useAuth()
  const navigate = useNavigate()
  const param = useParams().libraryId
  const libs = useAsync(() => (ready && user ? librariesApi.list() : new Promise<never>(() => {})), [ready, user?.userId])

  if (ready && !user) {
    return (
      <div className="empty-state">
        <h1 className="h2">로그인하면 보관함을 볼 수 있어요</h1>
        <button type="button" className="btn light" onClick={() => login()}>
          로그인
        </button>
      </div>
    )
  }
  if (libs.error) return <p className="page error-text">{errorMessage(libs.error, '보관함을 불러오지 못했어요.')}</p>
  if (!libs.data) return <p className="page sub">불러오는 중…</p>

  const list = libs.data.content
  const selected = list.find((l) => String(l.libraryId) === param) ?? list[0]

  return (
    <div className="page stack gap-24">
      <div className="chips" role="tablist" aria-label="보관함">
        {list.map((l) => (
          <button
            key={l.libraryId}
            type="button"
            role="tab"
            aria-selected={l.libraryId === selected?.libraryId}
            className={`chip ${l.libraryId === selected?.libraryId ? 'on' : ''}`}
            onClick={() => navigate(`/library/${l.libraryId}`)}
          >
            {l.name}
          </button>
        ))}
      </div>
      {selected ? <LibraryPlaylists key={selected.libraryId} libraryId={selected.libraryId} name={selected.name} /> : <p className="sub">보관함이 없어요.</p>}
    </div>
  )
}

function LibraryPlaylists({ libraryId, name }: { libraryId: number; name: string }) {
  const { data, error, setData } = useAsync(() => librariesApi.playlists(libraryId), [libraryId])

  async function remove(playlistId: number) {
    await librariesApi.remove(libraryId, playlistId)
    setData((prev) => (prev ? { ...prev, content: prev.content.filter((p) => p.playlistId !== playlistId) } : prev))
  }

  return (
    <section className="stack gap-24" aria-labelledby="lib-name">
      <div className="stack gap-6">
        <span className="sub small strong">보관함</span>
        <h1 id="lib-name" className="h-display">
          {name}
        </h1>
      </div>

      {error != null && <p className="error-text">{errorMessage(error)}</p>}
      {!data && !error && <p className="sub">불러오는 중…</p>}
      {data && data.content.length === 0 && (
        <div className="empty-state small-pad">
          <Icon name="folder" size={48} strokeWidth={1.6} />
          <h2 className="h3">아직 담은 플레이리스트가 없어요</h2>
          <p className="sub">플레이리스트 화면에서 보관함 버튼을 눌러 담아 보세요.</p>
          <Link to="/" className="btn light">
            둘러보기
          </Link>
        </div>
      )}
      {data && data.content.length > 0 && (
        <div className="card-grid">
          {data.content.map((p) => (
            <PlaylistCard
              key={p.playlistId}
              playlistId={p.playlistId}
              title={p.title}
              ownerNickname={p.ownerNickname}
              likeCount={p.likeCount}
              action={
                <button type="button" className="btn outline xs self-start" onClick={() => remove(p.playlistId)}>
                  보관함에서 빼기
                </button>
              }
            />
          ))}
        </div>
      )}
    </section>
  )
}
