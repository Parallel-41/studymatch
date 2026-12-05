import type { ReactNode } from 'react'
import { cx } from './cx'

export type BadgeTone = 'neutral' | 'accent' | 'ok' | 'warn' | 'bad'

/** The six competency areas of the catalogue (ADR-0003), each with a fixed colour. */
export type AreaCode = 'PROG' | 'DB' | 'WEB' | 'QUAL' | 'MATH' | 'SOFT'

const TONES: Record<BadgeTone, string> = {
  neutral: 'border-line-strong bg-ink-800 text-muted',
  accent: 'border-accent/40 bg-accent-soft text-accent',
  ok: 'border-ok/40 bg-ok-soft text-ok',
  warn: 'border-warn/40 bg-warn-soft text-warn',
  bad: 'border-bad/40 bg-bad-soft text-bad',
}

// Full class names so that Tailwind finds them in the source.
const AREAS: Record<AreaCode, string> = {
  PROG: 'border-area-prog/40 bg-area-prog/15 text-area-prog',
  DB: 'border-area-db/40 bg-area-db/15 text-area-db',
  WEB: 'border-area-web/40 bg-area-web/15 text-area-web',
  QUAL: 'border-area-qual/40 bg-area-qual/15 text-area-qual',
  MATH: 'border-area-math/40 bg-area-math/15 text-area-math',
  SOFT: 'border-area-soft/40 bg-area-soft/15 text-area-soft',
}

type BadgeProps = {
  tone?: BadgeTone
  /** Colours the badge with the colour of a competency area instead of a tone. */
  area?: AreaCode
  children: ReactNode
  className?: string
}

export function Badge({ tone = 'neutral', area, children, className }: BadgeProps) {
  return (
    <span
      className={cx(
        'inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-xs font-semibold',
        area ? AREAS[area] : TONES[tone],
        className,
      )}
    >
      {children}
    </span>
  )
}
