import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client.ts'
import type { RankingPlaylist, RankingResponse } from '../api/types.ts'

// 좋아요 Top 100 (GET /api/v1/playlists/ranking)
export default function RankingPage() {
  const [items, setItems] = useState<RankingPlaylist[] | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let ignore = false
    api.get<RankingResponse>('/api/v1/playlists/ranking', { auth: false })
      .then((data) => { if (!ignore) setItems(data.items) })
      .catch((e) => { if (!ignore) setError(e instanceof Error ? e.message : String(e)) })
    return () => { ignore = true }
  }, [])

  return (
    <section>
      <h1>좋아요 랭킹</h1>
      {error && <p className="error">{error}</p>}
      {!error && !items && <p className="muted">불러오는 중...</p>}
      {items && items.length === 0 && <p className="muted">아직 랭킹이 없습니다.</p>}

      <ol className="ranking">
        {items?.map((p) => (
          <li key={p.playlistId}>
            <Link to={`/playlists/${p.playlistId}`}>{p.title}</Link>
            <span className="muted"> · {p.ownerNickname}</span>
          </li>
        ))}
      </ol>
    </section>
  )
}
