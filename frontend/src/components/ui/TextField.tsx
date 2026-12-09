import { useId, type InputHTMLAttributes } from 'react'
import { cx } from './cx'

type TextFieldProps = Omit<InputHTMLAttributes<HTMLInputElement>, 'id'> & {
  label: string
  hint?: string
  /** Shown under the field and announced with it; also marks the field as invalid. */
  error?: string
}

/**
 * A labelled input. The hint and the error are linked to the input with aria-describedby.
 * `className` styles the wrapper (label, input and messages); the other props go to the input.
 */
export function TextField({ label, hint, error, className, ...rest }: TextFieldProps) {
  const id = useId()
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const describedBy = [hint && hintId, error && errorId].filter(Boolean).join(' ') || undefined

  return (
    <div className={cx('flex flex-col gap-1.5', className)}>
      <label htmlFor={id} className="text-sm font-semibold text-fg">
        {label}
      </label>
      <input
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        className={cx(
          'h-10 rounded-lg border bg-ink-850 px-3 text-fg placeholder:text-faint',
          'focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-accent',
          error ? 'border-bad' : 'border-line-strong',
        )}
        {...rest}
      />
      {hint && <p id={hintId} className="m-0 text-xs text-faint">{hint}</p>}
      {error && <p id={errorId} className="m-0 text-xs text-bad">{error}</p>}
    </div>
  )
}
