import { Link } from 'react-router-dom'
import { errorMessage } from '../api/client.ts'
import { playlistsApi } from '../api/endpoints.ts'
import Cover from '../components/Cover.tsx'
import Icon from '../components/Icon.tsx'
import { useAsync } from '../lib/useAsync.ts'

// 좋아요 Top 100 (GET /api/v1/playlists/ranking). 로그인하지 않아도 볼 수 있다.
export default function RankingPage() {
  const { data, error, loading } = useAsync(() => playlistsApi.ranking(), [])
  const items = data?.items ?? []
  const podium = items.slice(0, 3)
  const rest = items.slice(3)

  return (
    <div className="stack">
      <section className="hero" style={{ ['--hero' as string]: '#6B4E1F' }}>
        <span className="small strong">로그인하지 않아도 볼 수 있어요</span>
        <h1 className="hero-title">좋아요 Top 100</h1>
        <p className="hero-desc">가장 좋아요를 많이 받은 플레이리스트들이에요.</p>
      </section>

      <div className="page stack gap-24">
        {loading && <p className="sub">불러오는 중…</p>}
        {error != null && <p className="error-text">{errorMessage(error, '랭킹을 불러오지 못했어요.')}</p>}
        {!loading && !error && items.length === 0 && <p className="sub">아직 좋아요를 받은 플레이리스트가 없어요.</p>}

        {podium.length > 0 && (
          <section aria-label="1위부터 3위" className="podium">
            {podium.map((p, i) => (
              <Link key={p.playlistId} to={`/playlists/${p.playlistId}`} className="card podium-card">
                <span className={`podium-rank ${i === 0 ? 'first' : ''}`}>{i + 1}</span>
                <Cover id={p.playlistId} size={88} />
                <span className="stack gap-4 min0">
                  <span className="ellipsis podium-title">{p.title}</span>
                  <span className="sub small">{p.ownerNickname}</span>
                  <LikeCount count={p.likeCount} />
                </span>
              </Link>
            ))}
          </section>
        )}

        {rest.length > 0 && (
          <section aria-label="4위부터" className="table-scroll">
            <ol className="rank-list" start={4}>
              {rest.map((p, i) => (
                <li key={p.playlistId}>
                  <Link to={`/playlists/${p.playlistId}`} className="rank-row">
                    <span className="rank-no">{i + 4}</span>
                    <Cover id={p.playlistId} size={40} radius={4} />
                    <span className="ellipsis strong">{p.title}</span>
                    <span className="sub ellipsis">{p.ownerNickname}</span>
                    <LikeCount count={p.likeCount} />
                  </Link>
                </li>
              ))}
            </ol>
          </section>
        )}
      </div>
    </div>
  )
}

function LikeCount({ count }: { count: number }) {
  return (
    <span className="rank-likes" aria-label={`좋아요 ${count.toLocaleString()}개`}>
      <Icon name="heart" size={14} filled />
      {count.toLocaleString()}
    </span>
  )
}
