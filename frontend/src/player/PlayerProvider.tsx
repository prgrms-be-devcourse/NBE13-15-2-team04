import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { PlayerContext, type PlayerState, type PreviewTrack } from './player-context.ts'

// 음량은 브라우저에 저장해 두고 다음 방문 때도 그대로 쓴다.
const VOLUME_KEY = 'ppl.player.volume'
// iTunes 미리듣기는 원음이 커서 처음엔 절반으로 시작한다.
const DEFAULT_VOLUME = 0.5

function loadVolume(): number {
  try {
    const saved = Number(localStorage.getItem(VOLUME_KEY))
    if (localStorage.getItem(VOLUME_KEY) !== null && saved >= 0 && saved <= 1) return saved
  } catch {
    // 시크릿 창 등에서 저장소를 못 쓰면 기본값을 쓴다.
  }
  return DEFAULT_VOLUME
}

// 페이지를 옮겨도 미리듣기가 끊기지 않도록 앱 전체에서 audio 하나를 함께 쓴다.
export default function PlayerProvider({ children }: { children: ReactNode }) {
  const audioRef = useRef<HTMLAudioElement | null>(null)
  const [queue, setQueue] = useState<PreviewTrack[]>([])
  const [current, setCurrent] = useState<PreviewTrack | null>(null)
  const [playing, setPlaying] = useState(false)
  const [progress, setProgress] = useState(0)
  const [duration, setDuration] = useState(0)
  const [volume, setVolumeState] = useState(loadVolume)
  const [muted, setMuted] = useState(false)

  if (audioRef.current === null && typeof Audio !== 'undefined') {
    audioRef.current = new Audio()
  }

  // 사람 귀는 소리 크기를 로그 단위로 느껴서, 슬라이더 값을 그대로 쓰면 절반 아래에서만 음량이 바뀌는 것처럼 들린다.
  // 제곱해서 넣으면 슬라이더 전체 구간에서 고르게 줄고 는다. (iOS Safari 는 audio.volume 을 무시하고 기기 음량을 쓴다)
  useEffect(() => {
    const audio = audioRef.current
    if (!audio) return
    audio.volume = volume * volume
    audio.muted = muted
  }, [volume, muted])

  const setVolume = useCallback((next: number) => {
    const v = Math.min(1, Math.max(0, next))
    setVolumeState(v)
    // 슬라이더를 올리면 음소거도 풀린다.
    if (v > 0) setMuted(false)
    try {
      localStorage.setItem(VOLUME_KEY, String(v))
    } catch {
      // 저장 실패는 무시한다. (이번 방문 동안은 그대로 적용됨)
    }
  }, [])

  const toggleMute = useCallback(() => {
    // 슬라이더가 0인 상태에서 음소거를 풀면 들리지 않으므로 기본값으로 되돌린다.
    if (muted && volume === 0) setVolume(DEFAULT_VOLUME)
    setMuted((m) => !m)
  }, [muted, volume, setVolume])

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
    () => ({
      current,
      playing,
      progress,
      duration,
      volume,
      muted,
      play,
      toggle,
      prev: () => step(-1),
      next: () => step(1),
      stop,
      setVolume,
      toggleMute,
    }),
    [current, playing, progress, duration, volume, muted, play, toggle, step, stop, setVolume, toggleMute],
  )

  return <PlayerContext.Provider value={value}>{children}</PlayerContext.Provider>
}
