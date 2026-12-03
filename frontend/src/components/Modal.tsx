import { useEffect, useRef, type ReactNode } from 'react'
import Icon from './Icon.tsx'

interface Props {
  title: string
  onClose: () => void
  children: ReactNode
}

// 가운데 뜨는 대화상자. Esc 나 바깥을 누르면 닫힌다.
export default function Modal({ title, onClose, children }: Props) {
  const ref = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const dialog = ref.current
    if (dialog && !dialog.open) dialog.showModal()
    return () => dialog?.close()
  }, [])

  return (
    <dialog
      ref={ref}
      className="modal"
      aria-labelledby="modal-title"
      onCancel={(e) => {
        e.preventDefault()
        onClose()
      }}
      onClick={(e) => {
        if (e.target === ref.current) onClose()
      }}
    >
      <div className="modal-body">
        <div className="row between">
          <h2 id="modal-title" className="modal-title">
            {title}
          </h2>
          <button type="button" className="icon-btn" aria-label="닫기" onClick={onClose}>
            <Icon name="close" />
          </button>
        </div>
        {children}
      </div>
    </dialog>
  )
}
