import { useSearchParams } from 'react-router-dom'
import type { PlaylistSort } from '../api/types.ts'
import Icon from '../components/Icon.tsx'
import PlaylistCard from '../components/PlaylistCard.tsx'
import SortChips from '../components/SortChips.tsx'
import { isPlaylistSort, usePublicPlaylists } from '../lib/usePublicPlaylists.ts'

// 공개 플레이리스트 제목 검색 결과 (/search?q=출근&sort=likes). 검색어는 헤더 검색창에서 입력한다.
// 검색어·정렬을 주소에 두어 새로고침하거나 링크를 공유해도 같은 결과가 나온다.
export default function SearchPage() {
  const [params, setParams] = useSearchParams()
  const q = (params.get('q') ?? '').trim()
  const sortParam = params.get('sort')
  const sort: PlaylistSort = isPlaylistSort(sortParam) ? sortParam : 'latest'

  if (!q) {
    return (
      <div className="empty-state">
        <Icon name="search" size={48} strokeWidth={1.8} />
        <h1 className="h2">어떤 플레이리스트를 찾고 있나요?</h1>
        <p className="sub">위 검색창에 제목을 입력해 보세요. 공개된 플레이리스트에서 찾아 드려요.</p>
      </div>
    )
  }

  function changeSort(next: PlaylistSort) {
    setParams(
      (prev) => {
        const p = new URLSearchParams(prev)
        p.set('sort', next)
        return p
      },
      { replace: true },
    )
  }

  return <Results q={q} sort={sort} onSortChange={changeSort} />
}

function Results({ q, sort, onSortChange }: { q: string; sort: PlaylistSort; onSortChange: (s: PlaylistSort) => void }) {
  const { items, hasNext, loading, error, loadMore } = usePublicPlaylists(sort, q)

  return (
    <div className="page stack gap-24">
      <div className="row between wrap gap-12">
        <h1 className="h2 min0">
          <span className="ellipsis">‘{q}’</span> 검색 결과
        </h1>
        <SortChips value={sort} onChange={onSortChange} />
      </div>

      {error && <p className="error-text">{error}</p>}
      {!loading && !error && items.length === 0 && (
        <div className="empty-state boxed small-pad">
          <Icon name="search" size={40} strokeWidth={1.8} />
          <p className="strong">‘{q}’와(과) 일치하는 플레이리스트가 없어요</p>
          <p className="sub small">맞춤법을 확인하거나 더 짧은 단어로 검색해 보세요.</p>
        </div>
      )}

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
    </div>
  )
}
