import { useEffect, useState } from 'react'
import { errorMessage } from '../api/client.ts'
import { playlistsApi } from '../api/endpoints.ts'
import type { PlaylistSort, PlaylistSummary } from '../api/types.ts'

export const PLAYLIST_SORTS: { value: PlaylistSort; label: string }[] = [
  { value: 'latest', label: '최신순' },
  { value: 'likes', label: '좋아요순' },
]

// 주소(?sort=)처럼 밖에서 받은 값이 올바른 정렬인지 확인한다.
export const isPlaylistSort = (v: string | null): v is PlaylistSort => PLAYLIST_SORTS.some((s) => s.value === v)

// 공개 플레이리스트 목록을 "더 보기"로 이어 붙여 가져온다. (홈의 모두의 플레이리스트, 검색 결과)
// 정렬이나 검색어가 바뀌면 첫 페이지부터 다시 불러온다.
export function usePublicPlaylists(sort: PlaylistSort, q = '') {
  const [items, setItems] = useState<PlaylistSummary[]>([])
  const [page, setPage] = useState(0)
  const [hasNext, setHasNext] = useState(false)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  // 조건이 바뀐 렌더에서 바로 비워서, 이전 조건의 결과가 잠깐이라도 보이지 않게 한다.
  const key = `${sort}|${q}`
  const [prevKey, setPrevKey] = useState(key)
  if (prevKey !== key) {
    setPrevKey(key)
    setPage(0)
    setItems([])
    setHasNext(false)
    setLoading(true)
  }

  useEffect(() => {
    let ignore = false
    setLoading(true)
    setError(null)
    playlistsApi
      .list(sort, page, 20, q)
      .then((res) => {
        if (ignore) return
        setItems((prev) => (page === 0 ? res.content : [...prev, ...res.content]))
        setHasNext(res.hasNext)
      })
      .catch((e) => {
        if (!ignore) setError(errorMessage(e, '목록을 불러오지 못했어요.'))
      })
      .finally(() => {
        if (!ignore) setLoading(false)
      })
    return () => {
      ignore = true
    }
  }, [sort, q, page])

  return { items, hasNext, loading, error, loadMore: () => setPage((p) => p + 1) }
}
