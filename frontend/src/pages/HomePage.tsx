import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client.ts'
import type { PageResponse, PlaylistSort, PlaylistSummary } from '../api/types.ts'

const SORTS: { value: PlaylistSort; label: string }[] = [
  { value: 'latest', label: '최신순' },
  { value: 'likes', label: '좋아요순' },
]

// 공개 플레이리스트 목록 (GET /api/v1/playlists)
export default function HomePage() {
  const [sort, setSort] = useState<PlaylistSort>('latest')
  const [page, setPage] = useState<PageResponse<PlaylistSummary> | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let ignore = false
    setError(null)
    api.get<PageResponse<PlaylistSummary>>(`/api/v1/playlists?sort=${sort}&page=0&size=20`, { auth: false })
      .then((data) => { if (!ignore) setPage(data) })
      .catch((e) => { if (!ignore) setError(e instanceof Error ? e.message : String(e)) })
    return () => { ignore = true }
  }, [sort])

  return (
    <section>
      <div className="section-head">
        <h1>공개 플레이리스트</h1>
        <div className="tabs">
          {SORTS.map((s) => (
            <button
              key={s.value}
              className={s.value === sort ? 'tab active' : 'tab'}
              onClick={() => setSort(s.value)}
            >
              {s.label}
            </button>
          ))}
        </div>
      </div>

      {error && <p className="error">{error}</p>}
      {!error && !page && <p className="muted">불러오는 중...</p>}
      {page && page.content.length === 0 && <p className="muted">아직 공개된 플레이리스트가 없습니다.</p>}

      <ul className="cards">
        {page?.content.map((p) => (
          <li key={p.playlistId} className="card">
            <Link to={`/playlists/${p.playlistId}`}>
              <strong>{p.title}</strong>
              <span className="muted">{p.ownerNickname} · ♥ {p.likeCount}</span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  )
}
