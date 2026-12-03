import { coverColors } from '../lib/format.ts'

interface Props {
  id: number
  // 곡 앨범 이미지. 4장이 있으면 2x2 로 붙이고, 모자라면 색 블록으로 채운다.
  images?: (string | null | undefined)[]
  size?: number | string
  radius?: number
  className?: string
}

// 플레이리스트 커버. 백엔드에 커버 이미지가 없어서 담긴 곡의 앨범 이미지나 색 블록으로 만든다.
export default function Cover({ id, images = [], size, radius = 6, className }: Props) {
  const colors = coverColors(id)
  const urls = images.filter((u): u is string => !!u)
  const single = urls.length > 0 && urls.length < 4

  return (
    <span
      aria-hidden="true"
      className={`cover ${className ?? ''}`}
      style={{ width: size, height: size, borderRadius: radius }}
    >
      {single ? (
        <img src={urls[0]} alt="" className="cover-single" />
      ) : (
        colors.map((c, i) =>
          urls[i] ? <img key={i} src={urls[i]} alt="" /> : <span key={i} style={{ background: c }} />,
        )
      )}
    </span>
  )
}
