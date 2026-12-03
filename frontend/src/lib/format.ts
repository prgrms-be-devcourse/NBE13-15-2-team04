// 커버 이미지가 없는 플레이리스트에 쓰는 색. id 로 골라서 같은 플레이리스트는 늘 같은 색이 된다.
const PALETTE = ['#7A4E3B', '#2E5E73', '#8C6A2F', '#4B3F72', '#2F6B4F', '#8A3D4F', '#3D5A8A', '#6B6B3A', '#A05A2C', '#3A6E6E']

export function coverColors(id: number): string[] {
  const i = Math.abs(id) % PALETTE.length
  return [PALETTE[i], PALETTE[(i + 3) % 10], PALETTE[(i + 6) % 10], PALETTE[(i + 8) % 10]]
}

// 3:42 처럼 분:초로 쓴다.
export function formatDuration(ms: number | null | undefined): string {
  if (!ms || ms < 0) return '-'
  const total = Math.round(ms / 1000)
  return `${Math.floor(total / 60)}:${String(total % 60).padStart(2, '0')}`
}

// 28분, 1시간 5분
export function formatTotal(ms: number): string {
  const min = Math.round(ms / 60000)
  if (min < 60) return `${min}분`
  return `${Math.floor(min / 60)}시간 ${min % 60}분`
}

export function formatDateTime(value: string): string {
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return value
  return d.toLocaleString('ko-KR', { month: 'long', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

export function initial(name: string): string {
  return name.trim().charAt(0) || '?'
}
