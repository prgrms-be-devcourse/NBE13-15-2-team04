import { NavLink, Route, Routes } from 'react-router-dom'
import HomePage from './pages/HomePage.tsx'
import RankingPage from './pages/RankingPage.tsx'
import PlaylistDetailPage from './pages/PlaylistDetailPage.tsx'
import NotFoundPage from './pages/NotFoundPage.tsx'

export default function App() {
  return (
    <div className="app">
      <header className="header">
        <NavLink to="/" className="logo">PPL</NavLink>
        <nav className="nav">
          <NavLink to="/">둘러보기</NavLink>
          <NavLink to="/ranking">랭킹</NavLink>
        </nav>
        {/* TODO: 로그인 성공 핸들러를 프론트 리다이렉트 방식으로 바꾼 뒤 로그인 버튼과 /login/success 페이지 추가 */}
      </header>

      <main className="main">
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/ranking" element={<RankingPage />} />
          <Route path="/playlists/:playlistId" element={<PlaylistDetailPage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </main>
    </div>
  )
}
