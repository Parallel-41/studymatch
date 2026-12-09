import type { ButtonHTMLAttributes } from 'react'
import type { LucideIcon } from 'lucide-react'
import { cx } from './cx'

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger'

// Each variant sets its own border: without Tailwind's reset, buttons keep the browser's default border.
const VARIANTS: Record<ButtonVariant, string> = {
  primary: 'border-0 bg-accent text-accent-ink hover:bg-accent-strong',
  secondary: 'border border-line-strong bg-ink-800 text-fg hover:bg-ink-700',
  ghost: 'border-0 bg-transparent text-muted hover:bg-ink-800 hover:text-fg',
  danger: 'border-0 bg-bad-soft text-bad hover:bg-bad hover:text-ink-950',
}

const SIZES = {
  sm: 'h-8 gap-1.5 px-3 text-sm',
  md: 'h-10 gap-2 px-4 text-sm',
}

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: ButtonVariant
  size?: keyof typeof SIZES
  icon?: LucideIcon
}

/**
 * A button of the v1.1 interface. It is `type="button"` unless another type is given.
 * A button with only an icon has no text, so give it an `aria-label`.
 */
export function Button({ variant = 'primary', size = 'md', icon: Icon, className, children, type, ...rest }: ButtonProps) {
  return (
    <button
      type={type ?? 'button'}
      className={cx(
        'inline-flex cursor-pointer items-center justify-center rounded-lg font-semibold transition-colors',
        'disabled:cursor-not-allowed disabled:opacity-50',
        'focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent',
        VARIANTS[variant],
        SIZES[size],
        className,
      )}
      {...rest}
    >
      {Icon && <Icon size={16} aria-hidden="true" />}
      {children}
    </button>
  )
}
