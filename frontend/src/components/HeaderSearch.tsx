import { useState, type FormEvent } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import Icon from './Icon.tsx'

// 백엔드 검증과 같은 길이 제한 (PlaylistController: q 30자 이하)
const QUERY_MAX = 30

// 헤더의 플레이리스트 제목 검색창. 엔터를 누르면 /search?q= 로 이동한다.
export default function HeaderSearch() {
  const location = useLocation()
  const navigate = useNavigate()

  // 검색 결과 화면에서는 주소의 검색어를 입력칸에 보여 주고, 다른 화면으로 가면 비운다.
  const urlQuery = location.pathname === '/search' ? (new URLSearchParams(location.search).get('q') ?? '') : ''
  const [query, setQuery] = useState(urlQuery)
  const [prevUrlQuery, setPrevUrlQuery] = useState(urlQuery)
  if (prevUrlQuery !== urlQuery) {
    setPrevUrlQuery(urlQuery)
    setQuery(urlQuery)
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    const keyword = query.trim()
    if (!keyword) return
    const params = new URLSearchParams({ q: keyword })
    // 검색 결과 화면에서 다시 검색하면 고른 정렬을 유지한다.
    const sort = location.pathname === '/search' ? new URLSearchParams(location.search).get('sort') : null
    if (sort) params.set('sort', sort)
    navigate(`/search?${params}`)
  }

  return (
    <form role="search" className="search-box header-search" onSubmit={submit}>
      <label htmlFor="header-q" className="sr-only">
        플레이리스트 검색
      </label>
      <Icon name="search" />
      <input
        id="header-q"
        type="search"
        className="input pill"
        placeholder="플레이리스트 제목 검색"
        value={query}
        maxLength={QUERY_MAX}
        enterKeyHint="search"
        onChange={(e) => setQuery(e.target.value)}
      />
    </form>
  )
}
