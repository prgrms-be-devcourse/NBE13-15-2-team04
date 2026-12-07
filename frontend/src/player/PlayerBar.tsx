import type { CSSProperties } from 'react'
import Icon from '../components/Icon.tsx'
import { usePlayer } from './player-context.ts'

function sec(s: number): string {
  const t = Math.floor(s)
  return `${Math.floor(t / 60)}:${String(t % 60).padStart(2, '0')}`
}

// 화면 아래 미리듣기 바. 들은 곡이 없으면 보이지 않는다.
export default function PlayerBar() {
  const { current, playing, progress, duration, volume, muted, toggle, prev, next, stop, setVolume, toggleMute } =
    usePlayer()
  if (!current) return null

  const silent = muted || volume === 0
  const volumeIcon = silent ? 'volumeMute' : volume < 0.5 ? 'volumeLow' : 'volume'
  const shown = silent ? 0 : volume

  return (
    <footer className="player" aria-label="미리듣기">
      <div className="player-track">
        {current.imageUrl ? (
          <img src={current.imageUrl} alt="" className="player-art" />
        ) : (
          <span className="player-art" aria-hidden="true" />
        )}
        <span className="stack min0">
          <span className="ellipsis strong">{current.title}</span>
          <span className="ellipsis sub small">{current.artist}</span>
        </span>
      </div>

      <div className="player-center">
        <div className="player-controls">
          <button type="button" className="icon-btn" aria-label="이전 곡" onClick={prev}>
            <Icon name="prev" size={18} />
          </button>
          <button type="button" className="player-toggle" aria-label={playing ? '일시정지' : '재생'} onClick={toggle}>
            <Icon name={playing ? 'pause' : 'play'} size={14} />
          </button>
          <button type="button" className="icon-btn" aria-label="다음 곡" onClick={next}>
            <Icon name="next" size={18} />
          </button>
        </div>
        <div className="player-progress">
          <span>{sec(progress * duration)}</span>
          <span className="bar">
            <span style={{ width: `${progress * 100}%` }} />
          </span>
          <span>{sec(duration || 30)}</span>
        </div>
      </div>

      <div className="player-right">
        <span className="sub small">{current.previewUrl ? '30초 미리듣기' : '미리듣기가 없는 곡이에요'}</span>
        <div className="player-volume">
          <button type="button" className="icon-btn" aria-label={silent ? '음소거 해제' : '음소거'} onClick={toggleMute}>
            <Icon name={volumeIcon} size={18} />
          </button>
          <input
            type="range"
            min={0}
            max={1}
            step={0.01}
            value={shown}
            aria-label="음량"
            aria-valuetext={`${Math.round(shown * 100)}%`}
            style={{ '--fill': `${shown * 100}%` } as CSSProperties}
            onChange={(e) => setVolume(Number(e.target.value))}
          />
        </div>
        <button type="button" className="icon-btn" aria-label="미리듣기 닫기" onClick={stop}>
          <Icon name="close" size={18} />
        </button>
      </div>
    </footer>
  )
}
