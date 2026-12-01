import { useParams } from 'react-router-dom'

// TODO: 상세 조회 API(GET /api/v1/playlists/{playlistId})가 main 에 머지되면 연결
export default function PlaylistDetailPage() {
  const { playlistId } = useParams()
  return (
    <section>
      <h1>플레이리스트 #{playlistId}</h1>
      <p className="muted">상세 화면은 준비 중입니다.</p>
    </section>
  )
}
