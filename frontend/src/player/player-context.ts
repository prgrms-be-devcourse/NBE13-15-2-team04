import { createContext, useContext } from 'react'

// 30초 미리듣기에 필요한 곡 정보 (PlaylistTrack, TrackSearchResult 둘 다 이 모양을 만족한다)
export interface PreviewTrack {
  key: string
  title: string
  artist: string
  imageUrl: string | null
  previewUrl: string | null
}

export interface PlayerState {
  current: PreviewTrack | null
  playing: boolean
  progress: number // 0~1
  duration: number // 초
  volume: number // 슬라이더 값 0~1 (실제 audio 음량은 이 값의 제곱)
  muted: boolean
  // queue 를 넘기면 이전·다음 곡 버튼이 그 목록 안에서 움직인다.
  play: (track: PreviewTrack, queue?: PreviewTrack[]) => void
  toggle: () => void
  prev: () => void
  next: () => void
  stop: () => void
  setVolume: (volume: number) => void
  toggleMute: () => void
}

export const PlayerContext = createContext<PlayerState | null>(null)

export function usePlayer(): PlayerState {
  const ctx = useContext(PlayerContext)
  if (!ctx) throw new Error('PlayerProvider 안에서만 쓸 수 있어요.')
  return ctx
}
