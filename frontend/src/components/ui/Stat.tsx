import type { ReactNode } from 'react'
import type { LucideIcon } from 'lucide-react'

type StatProps = {
  label: string
  value: ReactNode
  hint?: string
  icon?: LucideIcon
}

/** One number of a dashboard, with its label first for screen readers. */
export function Stat({ label, value, hint, icon: Icon }: StatProps) {
  return (
    <div className="rounded-xl border border-line bg-ink-900 p-4">
      <dl className="m-0">
        <dt className="flex items-center gap-2 text-sm text-muted">
          {Icon && <Icon size={16} aria-hidden="true" className="text-accent" />}
          {label}
        </dt>
        <dd className="m-0 mt-1 text-2xl font-extrabold text-fg">{value}</dd>
      </dl>
      {hint && <p className="m-0 mt-1 text-xs text-faint">{hint}</p>}
    </div>
  )
}
