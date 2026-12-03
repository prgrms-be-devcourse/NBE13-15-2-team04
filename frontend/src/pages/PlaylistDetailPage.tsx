import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { ApiError, errorMessage, isApiError } from '../api/client.ts'
import { collabApi, librariesApi, playlistsApi, tracksApi } from '../api/endpoints.ts'
import type { Collaborator, Invite, Library, PlaylistDetail, PlaylistTrack } from '../api/types.ts'
import { useAuth } from '../auth/auth-context.ts'
import Cover from '../components/Cover.tsx'
import Icon from '../components/Icon.tsx'
import PlaylistFormModal from '../components/PlaylistFormModal.tsx'
import { coverColors, formatDateTime, formatDuration, formatTotal, initial } from '../lib/format.ts'
import { useAsync } from '../lib/useAsync.ts'
import { usePlayer, type PreviewTrack } from '../player/player-context.ts'

const ROLE_LABEL = { OWNER: 'OWNER', COLLABORATOR: '편집자', VIEWER: '' } as const

export default function PlaylistDetailPage() {
  const id = Number(useParams().playlistId)
  const { ready, user } = useAuth()
  // 로그인 상태가 확인된 뒤에 불러와야 내 역할(myRole)과 좋아요 여부가 맞게 온다.
  const detail = useAsync<PlaylistDetail>(
    () => (ready ? playlistsApi.detail(id) : new Promise<PlaylistDetail>(() => {})),
    [id, ready, user?.userId],
  )

  if (!Number.isInteger(id)) return <Message title="플레이리스트를 찾을 수 없어요" />
  if (detail.error) {
    if (isApiError(detail.error, 'PRIVATE_PLAYLIST')) {
      return <Message title="비공개 플레이리스트예요" desc="만든 사람과 편집자만 볼 수 있어요." />
    }
    if (detail.error instanceof ApiError && detail.error.status === 404) {
      return <Message title="플레이리스트를 찾을 수 없어요" desc="삭제됐거나 주소가 잘못됐어요." />
    }
    return <Message title="불러오지 못했어요" desc={errorMessage(detail.error)} />
  }
  if (!detail.data) return <p className="page sub">불러오는 중…</p>

  return <Detail key={id} data={detail.data} setData={detail.setData} reload={detail.reload} />
}

function Message({ title, desc }: { title: string; desc?: string }) {
  return (
    <div className="empty-state">
      <h1 className="h2">{title}</h1>
      {desc && <p className="sub">{desc}</p>}
      <Link to="/" className="btn light">
        홈으로
      </Link>
    </div>
  )
}

interface DetailProps {
  data: PlaylistDetail
  setData: (fn: (prev: PlaylistDetail | null) => PlaylistDetail | null) => void
  reload: () => void
}

function Detail({ data, setData, reload }: DetailProps) {
  const navigate = useNavigate()
  const { user, refreshLibrary } = useAuth()
  const [editing, setEditing] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)

  const isOwner = data.myRole === 'OWNER'
  const canEdit = data.myRole === 'OWNER' || data.myRole === 'COLLABORATOR'

  const collaborators = useAsync(() => collabApi.collaborators(data.playlistId), [data.playlistId])

  // 곡의 addedBy(userId)를 닉네임으로 바꿀 때 쓴다. 나간 편집자는 목록에 없다.
  const names = useMemo(() => {
    const map = new Map<number, string>([[data.ownerId, data.ownerNickname]])
    collaborators.data?.forEach((c) => map.set(c.userId, c.nickname))
    return map
  }, [data.ownerId, data.ownerNickname, collaborators.data])

  const totalMs = data.tracks.reduce((sum, t) => sum + (t.durationMs ?? 0), 0)
  const heroColor = coverColors(data.playlistId)[0]

  const setTracks = (tracks: PlaylistTrack[]) => setData((prev) => (prev ? { ...prev, tracks } : prev))

  return (
    <div className="stack">
      <section className="hero hero-row" style={{ ['--hero' as string]: heroColor }} aria-label="플레이리스트 정보">
        <Cover id={data.playlistId} images={data.tracks.slice(0, 4).map((t) => t.imageUrl)} size={232} className="hero-cover" />
        <div className="stack gap-10 min0 grow">
          <span className="row gap-6 small strong">
            <Icon name={data.isPublic ? 'globe' : 'lock'} size={14} />
            {data.isPublic ? '공개 플레이리스트' : '비공개 플레이리스트'}
          </span>
          <h1 className="hero-title">{data.title}</h1>
          {data.description && <p className="hero-desc">{data.description}</p>}
          <div className="row wrap gap-6 small">
            <span className="avatar xs">{initial(data.ownerNickname)}</span>
            <strong>{data.ownerNickname}</strong>
            <span className="hero-meta">
              · 편집자 {collaborators.data?.length ?? 0}명 · {data.tracks.length}곡
              {totalMs > 0 && `, ${formatTotal(totalMs)}`} · 좋아요 {data.likeCount.toLocaleString()}
            </span>
          </div>
        </div>
      </section>

      <ActionBar data={data} setData={setData} canEdit={canEdit} isOwner={isOwner} onEdit={() => setEditing(true)} />

      {notice && (
        <p className="notice" role="status">
          {notice}
        </p>
      )}

      <div className="detail-body">
        <TrackList
          playlistId={data.playlistId}
          tracks={data.tracks}
          canEdit={canEdit}
          names={names}
          setTracks={setTracks}
          onConflict={(msg) => {
            setNotice(msg)
            reload()
          }}
        />
        <CollaboratorPanel
          playlistId={data.playlistId}
          ownerId={data.ownerId}
          ownerNickname={data.ownerNickname}
          isOwner={isOwner}
          myUserId={user?.userId ?? null}
          collaborators={collaborators.data ?? []}
          onChanged={collaborators.reload}
          onLeft={() => {
            refreshLibrary()
            navigate('/')
          }}
        />
      </div>

      {editing && (
        <PlaylistFormModal
          initial={{ title: data.title, description: data.description ?? '', isPublic: data.isPublic }}
          onClose={() => setEditing(false)}
          onSubmit={async (form) => {
            const updated = await playlistsApi.update(data.playlistId, form)
            setData((prev) => (prev ? { ...prev, ...updated } : prev))
            setEditing(false)
            refreshLibrary()
          }}
          onDelete={async () => {
            await playlistsApi.remove(data.playlistId)
            refreshLibrary()
            navigate('/')
          }}
        />
      )}
    </div>
  )
}

/* ───────────── 재생·좋아요·보관함·수정·곡 추가 ───────────── */

interface ActionBarProps {
  data: PlaylistDetail
  setData: DetailProps['setData']
  canEdit: boolean
  isOwner: boolean
  onEdit: () => void
}

function ActionBar({ data, setData, canEdit, isOwner, onEdit }: ActionBarProps) {
  const { user, login } = useAuth()
  const { play } = usePlayer()
  const [libOpen, setLibOpen] = useState(false)
  const [likeBusy, setLikeBusy] = useState(false)

  const queue = data.tracks.map(toPreview)
  const firstPlayable = queue.find((t) => t.previewUrl)

  async function toggleLike() {
    if (!user) return login()
    if (likeBusy) return
    setLikeBusy(true)
    const wasLiked = data.liked
    // 먼저 화면을 바꾸고, 실패하면 되돌린다.
    setData((prev) => (prev ? { ...prev, liked: !wasLiked, likeCount: prev.likeCount + (wasLiked ? -1 : 1) } : prev))
    try {
      if (wasLiked) {
        await playlistsApi.unlike(data.playlistId)
      } else {
        const res = await playlistsApi.like(data.playlistId)
        setData((prev) => (prev ? { ...prev, liked: res.liked, likeCount: res.likeCount } : prev))
      }
    } catch {
      setData((prev) => (prev ? { ...prev, liked: wasLiked, likeCount: prev.likeCount + (wasLiked ? 1 : -1) } : prev))
    } finally {
      setLikeBusy(false)
    }
  }

  return (
    <div className="action-bar">
      <button
        type="button"
        className="play-btn"
        aria-label="미리듣기 전체 재생"
        disabled={!firstPlayable}
        onClick={() => firstPlayable && play(firstPlayable, queue)}
      >
        <Icon name="play" size={22} />
      </button>
      <button
        type="button"
        className={`icon-btn lg ${data.liked ? 'accent' : ''}`}
        aria-label="좋아요"
        aria-pressed={data.liked}
        onClick={toggleLike}
      >
        <Icon name="heart" size={30} filled={data.liked} strokeWidth={1.8} />
      </button>
      <div className="popover-wrap">
        <button
          type="button"
          className="icon-btn lg"
          aria-label="보관함에 담기"
          aria-expanded={libOpen}
          onClick={() => (user ? setLibOpen((v) => !v) : login())}
        >
          <Icon name="folderPlus" size={28} strokeWidth={1.8} />
        </button>
        {libOpen && <LibraryPopover playlistId={data.playlistId} onClose={() => setLibOpen(false)} />}
      </div>
      {isOwner && (
        <button type="button" className="icon-btn lg" aria-label="정보 수정" onClick={onEdit}>
          <Icon name="pencil" size={26} strokeWidth={1.8} />
        </button>
      )}
      {data.myRole !== 'VIEWER' && <span className="role-badge">{ROLE_LABEL[data.myRole]}</span>}
      <span className="grow" />
      {canEdit && (
        <Link to={`/playlists/${data.playlistId}/tracks/new`} className="btn outline">
          <Icon name="plus" size={16} strokeWidth={2.4} />곡 추가
        </Link>
      )}
    </div>
  )
}

// 보관함 목록과, 각 보관함에 이 플레이리스트가 담겼는지
function LibraryPopover({ playlistId, onClose }: { playlistId: number; onClose: () => void }) {
  const ref = useRef<HTMLDivElement>(null)
  const [busyId, setBusyId] = useState<number | null>(null)
  const { data, error, setData } = useAsync(async () => {
    const libs = await librariesApi.list()
    const checks = await Promise.all(
      libs.content.map(async (lib: Library) => {
        const items = await librariesApi.playlists(lib.libraryId)
        return { ...lib, has: items.content.some((p) => p.playlistId === playlistId) }
      }),
    )
    return checks
  }, [playlistId])

  useEffect(() => {
    const onDown = (e: MouseEvent) => {
      if (!ref.current?.contains(e.target as Node)) onClose()
    }
    document.addEventListener('mousedown', onDown)
    return () => document.removeEventListener('mousedown', onDown)
  }, [onClose])

  async function toggle(libraryId: number, has: boolean) {
    setBusyId(libraryId)
    try {
      if (has) await librariesApi.remove(libraryId, playlistId)
      else await librariesApi.add(libraryId, playlistId)
      setData((prev) => prev?.map((l) => (l.libraryId === libraryId ? { ...l, has: !has } : l)) ?? prev)
    } finally {
      setBusyId(null)
    }
  }

  return (
    <div className="popover" role="dialog" aria-label="보관함에 담기" ref={ref}>
      <span className="menu-label">보관함에 담기</span>
      {!data && !error && <span className="sub small pad-8">불러오는 중…</span>}
      {error != null && <span className="sub small pad-8">보관함을 불러오지 못했어요.</span>}
      {data?.map((lib) => (
        <button
          key={lib.libraryId}
          type="button"
          className="menu-item between"
          aria-pressed={lib.has}
          disabled={busyId === lib.libraryId}
          onClick={() => toggle(lib.libraryId, lib.has)}
        >
          {lib.name}
          {lib.has && (
            <span className="accent">
              <Icon name="check" size={18} strokeWidth={2.6} />
            </span>
          )}
        </button>
      ))}
    </div>
  )
}

/* ───────────── 곡 목록 (끌어서 순서 바꾸기, 곡 빼기) ───────────── */

function toPreview(t: PlaylistTrack): PreviewTrack {
  return { key: `t-${t.trackId}`, title: t.title, artist: t.artist, imageUrl: t.imageUrl, previewUrl: t.previewUrl }
}

interface TrackListProps {
  playlistId: number
  tracks: PlaylistTrack[]
  canEdit: boolean
  names: Map<number, string>
  setTracks: (tracks: PlaylistTrack[]) => void
  onConflict: (message: string) => void
}

function TrackList({ playlistId, tracks, canEdit, names, setTracks, onConflict }: TrackListProps) {
  const { current, play } = usePlayer()
  const [dragIndex, setDragIndex] = useState<number | null>(null)
  // 곡을 놓을 자리. i 면 i번째 곡 앞 (tracks.length 면 맨 끝)
  const [dropAt, setDropAt] = useState<number | null>(null)
  const [error, setError] = useState<string | null>(null)
  const queue = tracks.map(toPreview)

  async function move(from: number, insertAt: number) {
    // 자기 자리 바로 앞뒤에 놓으면 그대로다.
    const to = insertAt > from ? insertAt - 1 : insertAt
    if (to === from) return
    const before = tracks
    const next = [...tracks]
    const [moved] = next.splice(from, 1)
    next.splice(to, 0, moved)
    setTracks(next) // 먼저 옮겨 보여 주고 서버 응답으로 맞춘다.
    setError(null)
    try {
      setTracks(await tracksApi.move(playlistId, moved.trackId, to + 1))
    } catch (e) {
      setTracks(before)
      if (isApiError(e, 'CONCURRENT_MODIFICATION') || isApiError(e, 'INVALID_POSITION')) {
        onConflict('다른 편집자가 먼저 목록을 바꿔서 새로 불러왔어요. 다시 옮겨 주세요.')
      } else {
        setError(errorMessage(e, '순서를 바꾸지 못했어요.'))
      }
    }
  }

  async function remove(track: PlaylistTrack) {
    if (!window.confirm(`'${track.title}'을(를) 플레이리스트에서 뺄까요?`)) return
    setError(null)
    try {
      await tracksApi.remove(playlistId, track.trackId)
      setTracks(tracks.filter((t) => t.trackId !== track.trackId))
    } catch (e) {
      if (isApiError(e, 'CONCURRENT_MODIFICATION')) onConflict('다른 편집자가 먼저 목록을 바꿔서 새로 불러왔어요.')
      else setError(errorMessage(e, '곡을 빼지 못했어요.'))
    }
  }

  function endDrag() {
    setDragIndex(null)
    setDropAt(null)
  }

  if (tracks.length === 0) {
    return (
      <section className="track-section empty-state small-pad" aria-label="곡 목록">
        <p className="strong">아직 담긴 곡이 없어요</p>
        {canEdit && <p className="sub small">오른쪽 위 ‘곡 추가’로 첫 곡을 담아 보세요.</p>}
      </section>
    )
  }

  return (
    <section className="track-section" aria-label="곡 목록">
      {error && (
        <p className="error-text" role="alert">
          {error}
        </p>
      )}
      <div className="table-scroll">
        <div className={`track-table ${canEdit ? 'editable' : ''}`}>
          <div className="track-head">
            <span className="right">#</span>
            <span>제목</span>
            <span>앨범</span>
            <span>추가한 사람</span>
            <span className="right" aria-label="길이">
              <Icon name="clock" size={16} />
            </span>
            {canEdit && <span />}
          </div>

          <ol
            className="track-rows"
            onDragOver={(e) => {
              if (dragIndex !== null) e.preventDefault()
            }}
            onDrop={(e) => {
              e.preventDefault()
              if (dragIndex !== null && dropAt !== null) move(dragIndex, dropAt)
              endDrag()
            }}
          >
            {tracks.map((t, i) => {
              const isCurrent = current?.key === `t-${t.trackId}`
              return (
                <li
                  key={t.trackId}
                  className={`track-row ${isCurrent ? 'current' : ''} ${dragIndex === i ? 'dragging' : ''} ${dropAt === i ? 'drop-before' : ''} ${
                    dropAt === tracks.length && i === tracks.length - 1 ? 'drop-after' : ''
                  }`}
                  onDragOver={(e) => {
                    if (dragIndex === null) return
                    e.preventDefault()
                    const rect = e.currentTarget.getBoundingClientRect()
                    setDropAt(e.clientY < rect.top + rect.height / 2 ? i : i + 1)
                  }}
                >
                  <span className="right track-no">{i + 1}</span>
                  <button type="button" className="track-main" onClick={() => play(toPreview(t), queue)}>
                    {t.imageUrl ? <img src={t.imageUrl} alt="" className="track-art" /> : <span className="track-art" />}
                    <span className="stack min0">
                      <span className="ellipsis track-title">{t.title}</span>
                      <span className="ellipsis sub small">{t.artist}</span>
                    </span>
                  </button>
                  <span className="ellipsis sub">{t.album ?? '-'}</span>
                  <span className="ellipsis sub">{t.addedBy != null ? names.get(t.addedBy) ?? '나간 편집자' : '-'}</span>
                  <span className="right sub">{formatDuration(t.durationMs)}</span>
                  {canEdit && (
                    <span className="track-tools">
                      <button
                        type="button"
                        className="icon-btn grip"
                        aria-label={`${t.title} 순서 바꾸기 (끌어서 이동)`}
                        draggable
                        onDragStart={(e) => {
                          e.dataTransfer.effectAllowed = 'move'
                          e.dataTransfer.setData('text/plain', String(t.trackId))
                          // 손잡이가 아니라 줄 전체가 끌려가는 것처럼 보이게 한다.
                          const row = e.currentTarget.closest('li')
                          if (row) e.dataTransfer.setDragImage(row, 24, 28)
                          setDragIndex(i)
                        }}
                        onDragEnd={endDrag}
                      >
                        <Icon name="grip" size={18} />
                      </button>
                      <button type="button" className="icon-btn" aria-label={`${t.title} 빼기`} onClick={() => remove(t)}>
                        <Icon name="trash" size={18} />
                      </button>
                    </span>
                  )}
                </li>
              )
            })}
          </ol>
        </div>
      </div>
    </section>
  )
}

/* ───────────── 편집자 목록과 초대 링크 ───────────── */

interface CollaboratorPanelProps {
  playlistId: number
  ownerId: number
  ownerNickname: string
  isOwner: boolean
  myUserId: number | null
  collaborators: Collaborator[]
  onChanged: () => void
  onLeft: () => void
}

function CollaboratorPanel(props: CollaboratorPanelProps) {
  const { playlistId, ownerId, ownerNickname, isOwner, myUserId, collaborators, onChanged, onLeft } = props
  const [error, setError] = useState<string | null>(null)

  async function remove(c: Collaborator) {
    const self = c.userId === myUserId
    const question = self ? '이 플레이리스트에서 나갈까요? 더 이상 곡을 편집할 수 없어요.' : `${c.nickname} 님을 편집자에서 내보낼까요?`
    if (!window.confirm(question)) return
    setError(null)
    try {
      await collabApi.remove(playlistId, c.userId)
      if (self) onLeft()
      else onChanged()
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  return (
    <aside className="side-panel" aria-label="함께 편집하는 사람">
      <h2 className="h3">함께 편집하는 사람</h2>
      <ul className="stack gap-4">
        <li className="person">
          <span className="avatar sm">{initial(ownerNickname)}</span>
          <span className="stack min0 grow">
            <span className="strong">
              {ownerNickname}
              {ownerId === myUserId && ' (나)'}
            </span>
            <span className="sub xsmall">OWNER</span>
          </span>
        </li>
        {collaborators.map((c) => (
          <li key={c.userId} className="person">
            <span className="avatar sm alt">{initial(c.nickname)}</span>
            <span className="stack min0 grow">
              <span className="strong">
                {c.nickname}
                {c.userId === myUserId && ' (나)'}
              </span>
              <span className="sub xsmall">편집자</span>
            </span>
            {(isOwner || c.userId === myUserId) && (
              <button type="button" className="btn outline xs" onClick={() => remove(c)}>
                {c.userId === myUserId ? '나가기' : '내보내기'}
              </button>
            )}
          </li>
        ))}
      </ul>
      {error && <p className="error-text small">{error}</p>}
      {isOwner && <InviteBox playlistId={playlistId} />}
    </aside>
  )
}

function InviteBox({ playlistId }: { playlistId: number }) {
  const [invite, setInvite] = useState<Invite | null>(null)
  const [busy, setBusy] = useState(false)
  const [copied, setCopied] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const link = invite ? `${window.location.origin}/invite/${invite.inviteToken}` : ''

  async function create() {
    setBusy(true)
    setError(null)
    setCopied(false)
    try {
      setInvite(await collabApi.createInvite(playlistId))
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  async function copy() {
    try {
      await navigator.clipboard.writeText(link)
      setCopied(true)
    } catch {
      setError('복사하지 못했어요. 링크를 직접 선택해 복사해 주세요.')
    }
  }

  return (
    <div className="stack gap-10 divider-top">
      <span className="strong">초대 링크</span>
      {invite ? (
        <>
          <div className="row gap-8">
            <label htmlFor="invite-link" className="sr-only">
              초대 링크
            </label>
            <input id="invite-link" className="input grow" readOnly value={link} onFocus={(e) => e.currentTarget.select()} />
            <button type="button" className="btn light xs" onClick={copy}>
              {copied ? '복사됨' : '복사'}
            </button>
          </div>
          <p className="sub xsmall">{formatDateTime(invite.expiresAt)}까지 쓸 수 있어요.</p>
        </>
      ) : (
        <p className="sub xsmall">링크를 받은 사람이 수락하면 편집자가 돼요.</p>
      )}
      <p className="sub xsmall">새로 만들면 이전 링크는 더 이상 쓸 수 없어요.</p>
      {error && <p className="error-text small">{error}</p>}
      <button type="button" className={invite ? 'text-btn' : 'btn light xs self-start'} onClick={create} disabled={busy}>
        {invite ? '링크 다시 만들기' : '초대 링크 만들기'}
      </button>
    </div>
  )
}
