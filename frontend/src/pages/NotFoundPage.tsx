import { Link } from 'react-router-dom'

export default function NotFoundPage() {
  return (
    <div className="empty-state">
      <h1 className="h2">페이지를 찾을 수 없어요</h1>
      <p className="sub">주소가 바뀌었거나 없는 페이지예요.</p>
      <Link to="/" className="btn light">
        홈으로
      </Link>
    </div>
  )
}
