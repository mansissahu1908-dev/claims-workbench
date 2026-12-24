interface Props {
  question: string
  disabled?: boolean
  onConfirm: () => void
  onCancel: () => void
}

export function Confirm({ question, disabled, onConfirm, onCancel }: Props) {
  return (
    <div className="confirm" role="group" aria-label="Confirm">
      <p>{question}</p>
      <div className="row">
        <button type="button" className="primary" disabled={disabled} onClick={onConfirm}>Confirm</button>
        <button type="button" onClick={onCancel}>Cancel</button>
      </div>
    </div>
  )
}
