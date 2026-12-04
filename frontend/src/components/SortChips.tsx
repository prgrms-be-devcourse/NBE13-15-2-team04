import type { PlaylistSort } from '../api/types.ts'
import { PLAYLIST_SORTS } from '../lib/usePublicPlaylists.ts'

// 공개 플레이리스트 정렬 칩 (최신순 / 좋아요순)
export default function SortChips({ value, onChange }: { value: PlaylistSort; onChange: (next: PlaylistSort) => void }) {
  return (
    <div className="chips" role="group" aria-label="정렬">
      {PLAYLIST_SORTS.map((s) => (
        <button
          key={s.value}
          type="button"
          className={`chip ${s.value === value ? 'on' : ''}`}
          aria-pressed={s.value === value}
          onClick={() => s.value !== value && onChange(s.value)}
        >
          {s.label}
        </button>
      ))}
    </div>
  )
}
