import { useState, type FormEvent } from 'react'
import { errorMessage, isApiError } from '../api/client.ts'
import { usersApi } from '../api/endpoints.ts'
import type { User } from '../api/types.ts'
import Modal from './Modal.tsx'

interface Props {
  current: string
  onSaved: (user: User) => void
  onClose: () => void
}

// 백엔드 검증과 같은 길이 제한 (User.NICKNAME_MIN_LENGTH / NICKNAME_MAX_LENGTH, 앞뒤 공백 제외 글자 수)
const NICKNAME_MIN = 2
const NICKNAME_MAX = 20

const length = (s: string) => [...s].length

export default function NicknameModal({ current, onSaved, onClose }: Props) {
  const [nickname, setNickname] = useState(current)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const trimmed = nickname.trim()
  const count = length(trimmed)
  const unchanged = trimmed === current

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (count < NICKNAME_MIN || count > NICKNAME_MAX) {
      setError(`닉네임은 ${NICKNAME_MIN}~${NICKNAME_MAX}자여야 해요.`)
      return
    }
    if (unchanged) {
      onClose()
      return
    }
    setBusy(true)
    setError(null)
    try {
      onSaved(await usersApi.updateNickname(trimmed))
    } catch (err) {
      setError(isApiError(err, 'DUPLICATE_NICKNAME') ? '이미 다른 사람이 쓰고 있는 닉네임이에요.' : errorMessage(err))
      setBusy(false)
    }
  }

  return (
    <Modal title="닉네임 변경" onClose={onClose}>
      <form className="stack gap-20" onSubmit={submit}>
        <div className="field">
          <label htmlFor="nickname">닉네임</label>
          <input
            id="nickname"
            className="input"
            value={nickname}
            placeholder="2~20자"
            onChange={(e) => {
              setNickname(e.target.value)
              setError(null)
            }}
            autoFocus
            autoComplete="nickname"
          />
          <span className={`small ${count > NICKNAME_MAX ? 'error-text' : 'sub'}`}>
            플레이리스트와 편집자 목록에 이 이름으로 보여요. ({count}/{NICKNAME_MAX})
          </span>
        </div>

        {error && (
          <p className="error-text" role="alert">
            {error}
          </p>
        )}

        <div className="row gap-12 wrap">
          <span className="grow" />
          <button type="button" className="btn ghost" onClick={onClose}>
            취소
          </button>
          <button type="submit" className="btn primary" disabled={busy || unchanged || count < NICKNAME_MIN}>
            저장
          </button>
        </div>
      </form>
    </Modal>
  )
}
