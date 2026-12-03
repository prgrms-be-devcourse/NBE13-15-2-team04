import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import Cover from './Cover.tsx'
import Icon from './Icon.tsx'

interface Props {
  playlistId: number
  title: string
  ownerNickname: string
  likeCount?: number
  badge?: string
  // 카드 아래에 붙는 버튼 (보관함에서 빼기 등)
  action?: ReactNode
}

export default function PlaylistCard({ playlistId, title, ownerNickname, likeCount, badge, action }: Props) {
  return (
    <div className="card">
      <Link to={`/playlists/${playlistId}`} className="stack gap-8">
        <span className="card-cover">
          <Cover id={playlistId} size="100%" />
          {badge && <span className="card-badge">{badge}</span>}
        </span>
        <span className="ellipsis strong">{title}</span>
        <span className="row gap-6 sub small">
          {ownerNickname}
          {likeCount !== undefined && (
            <>
              {' · '}
              <Icon name="heart" size={13} filled />
              {likeCount.toLocaleString()}
            </>
          )}
        </span>
      </Link>
      {action}
    </div>
  )
}
