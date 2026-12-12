import './AsyncState.css'
import { messages } from '../i18n/messages'

type MessageStateProps = {
  message: string
  className?: string
}

type ErrorStateProps = {
  error: unknown
  onRetry: () => void
  className?: string
}

export function LoadingState({ message, className }: MessageStateProps) {
  return <p className={`async-state async-state-loading ${className ?? ''}`} role="status">{message}</p>
}

export function EmptyState({ message, className }: MessageStateProps) {
  return <p className={`async-state async-state-empty ${className ?? ''}`}>{message}</p>
}

export function ErrorState({ error, onRetry, className }: ErrorStateProps) {
  const message = error instanceof Error
    ? error.message
    : typeof error === 'string'
      ? error
      : 'Something went wrong.'

  return (
    <div className={`error-box async-state async-state-error ${className ?? ''}`} role="alert">
      <p>{message}</p>
      <button type="button" onClick={onRetry}>{messages.auth.retry}</button>
    </div>
  )
}
