import { Route, Routes } from 'react-router-dom'
import Header from './components/Header.tsx'
import Sidebar from './components/Sidebar.tsx'
import PlayerBar from './player/PlayerBar.tsx'
import HomePage from './pages/HomePage.tsx'
import RankingPage from './pages/RankingPage.tsx'
import SearchPage from './pages/SearchPage.tsx'
import PlaylistDetailPage from './pages/PlaylistDetailPage.tsx'
import AddTracksPage from './pages/AddTracksPage.tsx'
import LibraryPage from './pages/LibraryPage.tsx'
import InvitePage from './pages/InvitePage.tsx'
import SignInPage from './pages/SignInPage.tsx'
import LoginSuccessPage from './pages/LoginSuccessPage.tsx'
import NotFoundPage from './pages/NotFoundPage.tsx'

// 레이아웃: 위 헤더 / 왼쪽 내 라이브러리 / 가운데 화면 / 아래 미리듣기 바
export default function App() {
  return (
    <div className="app">
      <Header />
      <div className="body">
        <Sidebar />
        <main className="panel content">
          <Routes>
            <Route path="/" element={<HomePage />} />
            <Route path="/ranking" element={<RankingPage />} />
            <Route path="/search" element={<SearchPage />} />
            <Route path="/playlists/:playlistId" element={<PlaylistDetailPage />} />
            <Route path="/playlists/:playlistId/tracks/new" element={<AddTracksPage />} />
            <Route path="/library" element={<LibraryPage />} />
            <Route path="/library/:libraryId" element={<LibraryPage />} />
            <Route path="/invite/:token" element={<InvitePage />} />
            {/* 스프링 시큐리티가 기본 로그인 페이지로 /login 을 쓰므로, 같은 출처로 배포할 때 겹치지 않게 /signin 을 쓴다. */}
            <Route path="/signin" element={<SignInPage />} />
            {/* 백엔드가 소셜 로그인 뒤 보내는 주소 (LoginRedirectUrls) */}
            <Route path="/login/success" element={<LoginSuccessPage />} />
            <Route path="/login/fail" element={<SignInPage />} />
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </main>
      </div>
      <PlayerBar />
    </div>
  )
}
