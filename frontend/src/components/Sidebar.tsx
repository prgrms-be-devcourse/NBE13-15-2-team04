import { useState } from 'react'
import { Link, NavLink, useMatch } from 'react-router-dom'
import { usersApi } from '../api/endpoints.ts'
import { useAuth } from '../auth/auth-context.ts'
import { useAsync } from '../lib/useAsync.ts'
import Cover from './Cover.tsx'

type Tab = 'mine' | 'collab'

// 왼쪽 "내 라이브러리": 내가 만든 / 참여 중 플레이리스트, 보관함으로 가는 칩
export default function Sidebar() {
  const { ready, user, login } = useAuth()

  return (
    <aside className="panel sidebar" aria-label="내 라이브러리">
      <h2 className="sidebar-title">내 라이브러리</h2>
      {ready && user ? (
        <MyPlaylists />
      ) : (
        <div className="sidebar-empty">
          <p className="strong">플레이리스트를 만들어 보세요</p>
          <p className="sub small">로그인하면 친구를 초대해 함께 곡을 고를 수 있어요.</p>
          <button type="button" className="btn light small" onClick={() => login()}>
            로그인
          </button>
        </div>
      )}
    </aside>
  )
}

function MyPlaylists() {
  const { libraryVersion } = useAuth()
  const [tab, setTab] = useState<Tab>('mine')
  // 보관함 화면(/library, /library/:id)에 들어가면 보관함 칩을 켜고, 나오면 끈다.
  // 보관함 화면에서 다른 칩을 누르면 목록만 바뀌고 그 칩이 켜진다.
  const inLibrary = useMatch('/library/*') != null
  const [libraryOn, setLibraryOn] = useState(inLibrary)
  const [prevInLibrary, setPrevInLibrary] = useState(inLibrary)
  if (prevInLibrary !== inLibrary) {
    setPrevInLibrary(inLibrary)
    setLibraryOn(inLibrary)
  }
  const pick = (next: Tab) => {
    setTab(next)
    setLibraryOn(false)
  }
  const tabOn = (t: Tab) => tab === t && !libraryOn
  const { data, loading, error } = useAsync(
    () => (tab === 'mine' ? usersApi.myPlaylists() : usersApi.myCollaborations()),
    [tab, libraryVersion],
  )

  return (
    <>
      <div className="chips">
        <button type="button" className={`chip ${tabOn('mine') ? 'on' : ''}`} aria-pressed={tabOn('mine')} onClick={() => pick('mine')}>
          내가 만든
        </button>
        <button type="button" className={`chip ${tabOn('collab') ? 'on' : ''}`} aria-pressed={tabOn('collab')} onClick={() => pick('collab')}>
          참여 중
        </button>
        <Link
          to="/library"
          className={`chip ${libraryOn ? 'on' : ''}`}
          aria-current={inLibrary ? 'page' : undefined}
          onClick={() => setLibraryOn(true)}
        >
          보관함
        </Link>
      </div>

      <div className="stack">
        {loading && !data && <p className="sub small pad-8">불러오는 중…</p>}
        {error != null && <p className="sub small pad-8">목록을 불러오지 못했어요.</p>}
        {data && data.content.length === 0 && (
          <p className="sub small pad-8">
            {tab === 'mine' ? '아직 만든 플레이리스트가 없어요.' : '초대 링크를 받으면 여기에 보여요.'}
          </p>
        )}
        {data?.content.map((p) => (
          <NavLink key={p.playlistId} to={`/playlists/${p.playlistId}`} className="side-item">
            <Cover id={p.playlistId} size={48} radius={4} />
            <span className="stack gap-2 min0">
              <span className="ellipsis side-item-title">{p.title}</span>
              <span className="sub small">
                {tab === 'mine' ? (p.isPublic ? '공개' : '비공개') : `편집자 · ${p.ownerNickname}`}
              </span>
            </span>
          </NavLink>
        ))}
      </div>
    </>
  )
}
