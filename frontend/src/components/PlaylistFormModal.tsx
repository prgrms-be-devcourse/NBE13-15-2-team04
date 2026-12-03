import { useState, type FormEvent } from 'react'
import { errorMessage } from '../api/client.ts'
import type { PlaylistForm } from '../api/types.ts'
import Modal from './Modal.tsx'

interface Props {
  // 넘기면 수정, 없으면 새로 만들기
  initial?: PlaylistForm
  onSubmit: (form: PlaylistForm) => Promise<void>
  onDelete?: () => Promise<void>
  onClose: () => void
}

// 백엔드 검증과 같은 길이 제한 (PlaylistCreateRequest)
const TITLE_MAX = 30
const DESC_MAX = 200

export default function PlaylistFormModal({ initial, onSubmit, onDelete, onClose }: Props) {
  const editing = !!initial
  const [title, setTitle] = useState(initial?.title ?? '')
  const [description, setDescription] = useState(initial?.description ?? '')
  const [isPublic, setIsPublic] = useState(initial?.isPublic ?? true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (!title.trim()) {
      setError('제목을 입력해 주세요.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      await onSubmit({ title: title.trim(), description: description.trim(), isPublic })
    } catch (err) {
      setError(errorMessage(err))
      setBusy(false)
    }
  }

  async function remove() {
    if (!onDelete || !window.confirm('플레이리스트를 삭제할까요? 담긴 곡과 편집자 정보도 함께 사라져요.')) return
    setBusy(true)
    try {
      await onDelete()
    } catch (err) {
      setError(errorMessage(err))
      setBusy(false)
    }
  }

  return (
    <Modal title={editing ? '정보 수정' : '새 플레이리스트'} onClose={onClose}>
      <form className="stack gap-20" onSubmit={submit}>
        <div className="field">
          <label htmlFor="pl-title">제목</label>
          <input
            id="pl-title"
            className="input"
            value={title}
            maxLength={TITLE_MAX}
            placeholder="예: 동아리 MT 떼창"
            onChange={(e) => setTitle(e.target.value)}
            autoFocus
          />
        </div>
        <div className="field">
          <label htmlFor="pl-desc">
            설명 <span className="sub normal">(선택)</span>
          </label>
          <textarea
            id="pl-desc"
            className="input"
            rows={4}
            maxLength={DESC_MAX}
            placeholder="어떤 플레이리스트인지 한 줄로 알려 주세요"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
          />
        </div>
        <div className="row between gap-16 divider-y">
          <span className="stack gap-4">
            <span id="pl-public" className="strong">
              {isPublic ? '공개' : '비공개'}
            </span>
            <span className="sub small">
              {isPublic ? '누구나 보고 좋아요를 누를 수 있어요.' : '나와 편집자만 볼 수 있어요.'}
            </span>
          </span>
          <button
            type="button"
            role="switch"
            aria-checked={isPublic}
            aria-labelledby="pl-public"
            className={`switch ${isPublic ? 'on' : ''}`}
            onClick={() => setIsPublic((v) => !v)}
          >
            <span />
          </button>
        </div>

        {error && (
          <p className="error-text" role="alert">
            {error}
          </p>
        )}

        <div className="row gap-12 wrap">
          {editing && onDelete && (
            <button type="button" className="text-btn danger" onClick={remove} disabled={busy}>
              플레이리스트 삭제
            </button>
          )}
          <span className="grow" />
          <button type="button" className="btn ghost" onClick={onClose}>
            취소
          </button>
          <button type="submit" className="btn primary" disabled={busy}>
            {editing ? '저장' : '만들기'}
          </button>
        </div>
      </form>
    </Modal>
  )
}
