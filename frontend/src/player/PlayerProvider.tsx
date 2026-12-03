import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { PlayerContext, type PlayerState, type PreviewTrack } from './player-context.ts'

// 페이지를 옮겨도 미리듣기가 끊기지 않도록 앱 전체에서 audio 하나를 함께 쓴다.
export default function PlayerProvider({ children }: { children: ReactNode }) {
  const audioRef = useRef<HTMLAudioElement | null>(null)
  const [queue, setQueue] = useState<PreviewTrack[]>([])
  const [current, setCurrent] = useState<PreviewTrack | null>(null)
  const [playing, setPlaying] = useState(false)
  const [progress, setProgress] = useState(0)
  const [duration, setDuration] = useState(0)

  if (audioRef.current === null && typeof Audio !== 'undefined') {
    audioRef.current = new Audio()
  }

  const start = useCallback((track: PreviewTrack) => {
    const audio = audioRef.current
    setCurrent(track)
    setProgress(0)
    if (!audio || !track.previewUrl) {
      setPlaying(false)
      return
    }
    audio.src = track.previewUrl
    audio.play().then(
      () => setPlaying(true),
      () => setPlaying(false),
    )
  }, [])

  const play = useCallback(
    (track: PreviewTrack, nextQueue?: PreviewTrack[]) => {
      setQueue(nextQueue ?? [track])
      start(track)
    },
    [start],
  )

  const step = useCallback(
    (delta: number) => {
      const playable = queue.filter((t) => t.previewUrl)
      if (!current || playable.length === 0) return
      const i = playable.findIndex((t) => t.key === current.key)
      const target = playable[(i + delta + playable.length) % playable.length]
      start(target)
    },
    [queue, current, start],
  )

  const toggle = useCallback(() => {
    const audio = audioRef.current
    if (!audio || !current?.previewUrl) return
    if (audio.paused) {
      audio.play().then(
        () => setPlaying(true),
        () => setPlaying(false),
      )
    } else {
      audio.pause()
      setPlaying(false)
    }
  }, [current])

  const stop = useCallback(() => {
    audioRef.current?.pause()
    setPlaying(false)
    setCurrent(null)
  }, [])

  useEffect(() => {
    const audio = audioRef.current
    if (!audio) return
    const onTime = () => setProgress(audio.duration ? audio.currentTime / audio.duration : 0)
    const onMeta = () => setDuration(Number.isFinite(audio.duration) ? audio.duration : 0)
    const onEnded = () => setPlaying(false)
    audio.addEventListener('timeupdate', onTime)
    audio.addEventListener('loadedmetadata', onMeta)
    audio.addEventListener('ended', onEnded)
    return () => {
      audio.removeEventListener('timeupdate', onTime)
      audio.removeEventListener('loadedmetadata', onMeta)
      audio.removeEventListener('ended', onEnded)
    }
  }, [])

  const value = useMemo<PlayerState>(
    () => ({ current, playing, progress, duration, play, toggle, prev: () => step(-1), next: () => step(1), stop }),
    [current, playing, progress, duration, play, toggle, step, stop],
  )

  return <PlayerContext.Provider value={value}>{children}</PlayerContext.Provider>
}
