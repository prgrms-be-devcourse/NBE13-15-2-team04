import { useState } from 'react'
import { Link } from 'react-router-dom'
import { playlistsApi, usersApi } from '../api/endpoints.ts'
import type { PlaylistSort } from '../api/types.ts'
import { useAuth } from '../auth/auth-context.ts'
import Cover from '../components/Cover.tsx'
import PlaylistCard from '../components/PlaylistCard.tsx'
import SortChips from '../components/SortChips.tsx'
import { useAsync } from '../lib/useAsync.ts'
import { usePublicPlaylists } from '../lib/usePublicPlaylists.ts'

export default function HomePage() {
  const { user } = useAuth()
  return (
    <div className="page stack gap-36">
      {user && <QuickAccess />}
      <TopPreview />
      <PublicPlaylists />
    </div>
  )
}

// 로그인했으면 내가 만든·참여 중인 플레이리스트를 바로가기로 보여 준다.
function QuickAccess() {
  const { libraryVersion } = useAuth()
  const { data } = useAsync(async () => {
    const [mine, collab] = await Promise.all([usersApi.myPlaylists(0, 6), usersApi.myCollaborations(0, 6)])
    return [...mine.content, ...collab.content].slice(0, 6)
  }, [libraryVersion])

  if (!data || data.length === 0) return null
  return (
    <section className="stack gap-16" aria-labelledby="quick">
      <h1 id="quick" className="h1">
        다시 편집하기
      </h1>
      <div className="quick-grid">
        {data.map((p) => (
          <Link key={p.playlistId} to={`/playlists/${p.playlistId}`} className="quick-tile">
            <Cover id={p.playlistId} size={64} radius={0} />
            <span className="ellipsis">{p.title}</span>
          </Link>
        ))}
      </div>
    </section>
  )
}

function TopPreview() {
  const { data } = useAsync(() => playlistsApi.ranking(), [])
  const items = data?.items.slice(0, 5) ?? []
  if (items.length === 0) return null

  return (
    <section className="stack gap-16" aria-labelledby="top">
      <div className="row between baseline">
        <h2 id="top" className="h2">
          좋아요 Top 100
        </h2>
        <Link to="/ranking" className="sub strong small">
          모두 보기
        </Link>
      </div>
      <div className="card-grid">
        {items.map((p, i) => (
          <PlaylistCard
            key={p.playlistId}
            playlistId={p.playlistId}
            title={p.title}
            ownerNickname={p.ownerNickname}
            likeCount={p.likeCount}
            badge={String(i + 1)}
          />
        ))}
      </div>
    </section>
  )
}

function PublicPlaylists() {
  const [sort, setSort] = useState<PlaylistSort>('latest')
  const { items, hasNext, loading, error, loadMore } = usePublicPlaylists(sort)

  return (
    <section className="stack gap-16" aria-labelledby="all">
      <div className="row between wrap gap-12">
        <h2 id="all" className="h2">
          모두의 플레이리스트
        </h2>
        <SortChips value={sort} onChange={setSort} />
      </div>

      {error && <p className="error-text">{error}</p>}
      {!loading && !error && items.length === 0 && <p className="sub">아직 공개된 플레이리스트가 없어요.</p>}

      <div className="card-grid">
        {items.map((p) => (
          <PlaylistCard key={p.playlistId} playlistId={p.playlistId} title={p.title} ownerNickname={p.ownerNickname} likeCount={p.likeCount} />
        ))}
      </div>

      {loading && <p className="sub small center">불러오는 중…</p>}
      {!loading && hasNext && (
        <button type="button" className="btn outline center-self" onClick={loadMore}>
          더 보기
        </button>
      )}
    </section>
  )
}
