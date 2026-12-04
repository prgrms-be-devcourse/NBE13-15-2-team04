import { useEffect, useRef, useState } from 'react'
import { Link, NavLink, useNavigate } from 'react-router-dom'
import { playlistsApi } from '../api/endpoints.ts'
import { useAuth } from '../auth/auth-context.ts'
import { initial } from '../lib/format.ts'
import HeaderSearch from './HeaderSearch.tsx'
import Icon from './Icon.tsx'
import NicknameModal from './NicknameModal.tsx'
import PlaylistFormModal from './PlaylistFormModal.tsx'

export default function Header() {
  const { ready, user, setUser, logout, refreshLibrary } = useAuth()
  const navigate = useNavigate()
  const [creating, setCreating] = useState(false)
  const [menuOpen, setMenuOpen] = useState(false)
  const [editingNickname, setEditingNickname] = useState(false)
  const menuRef = useRef<HTMLDivElement>(null)

  // 메뉴 바깥을 누르면 닫는다.
  useEffect(() => {
    if (!menuOpen) return
    const onDown = (e: MouseEvent) => {
      if (!menuRef.current?.contains(e.target as Node)) setMenuOpen(false)
    }
    document.addEventListener('mousedown', onDown)
    return () => document.removeEventListener('mousedown', onDown)
  }, [menuOpen])

  return (
    <header className="header">
      <Link to="/" className="logo">
        <span className="logo-mark">
          <Icon name="music" size={18} strokeWidth={2.4} />
        </span>
        PPL
      </Link>

      <nav aria-label="주요 메뉴" className="nav">
        <NavLink to="/" end className="nav-pill">
          <Icon name="home" />
          홈
        </NavLink>
        <NavLink to="/ranking" className="nav-pill">
          <Icon name="trophy" />
          랭킹 Top 100
        </NavLink>
      </nav>

      <HeaderSearch />

      {ready && user && (
        <>
          <button type="button" className="btn light small" onClick={() => setCreating(true)}>
            <Icon name="plus" size={16} strokeWidth={2.6} />
            새 플레이리스트
          </button>
          <div className="menu-wrap" ref={menuRef}>
            <button
              type="button"
              className="avatar-btn"
              aria-label={`내 정보 (${user.nickname})`}
              aria-expanded={menuOpen}
              onClick={() => setMenuOpen((v) => !v)}
            >
              <span className="avatar">{initial(user.nickname)}</span>
            </button>
            {menuOpen && (
              <div className="menu" role="menu">
                <span className="menu-label">{user.nickname}</span>
                <Link to="/library" role="menuitem" className="menu-item" onClick={() => setMenuOpen(false)}>
                  <Icon name="folder" size={18} />
                  보관함
                </Link>
                <button
                  type="button"
                  role="menuitem"
                  className="menu-item"
                  onClick={() => {
                    setMenuOpen(false)
                    setEditingNickname(true)
                  }}
                >
                  <Icon name="pencil" size={18} />
                  닉네임 변경
                </button>
                <button
                  type="button"
                  role="menuitem"
                  className="menu-item"
                  onClick={async () => {
                    setMenuOpen(false)
                    await logout()
                    navigate('/')
                  }}
                >
                  <Icon name="logout" size={18} />
                  로그아웃
                </button>
              </div>
            )}
          </div>
        </>
      )}
      {ready && !user && (
        <Link to="/signin" className="btn light small">
          로그인
        </Link>
      )}

      {editingNickname && user && (
        <NicknameModal
          current={user.nickname}
          onClose={() => setEditingNickname(false)}
          onSaved={(updated) => {
            setUser(updated)
            setEditingNickname(false)
          }}
        />
      )}

      {creating && (
        <PlaylistFormModal
          onClose={() => setCreating(false)}
          onSubmit={async (form) => {
            const created = await playlistsApi.create(form)
            setCreating(false)
            refreshLibrary()
            navigate(`/playlists/${created.playlistId}`)
          }}
        />
      )}
    </header>
  )
}
