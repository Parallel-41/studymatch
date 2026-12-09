import { Waypoints } from 'lucide-react'

/** The StudyMatch mark and name. `compact` shows only the mark (collapsed sidebar, small screens). */
export function Logo({ compact = false }: { compact?: boolean }) {
  return (
    <span className="inline-flex items-center gap-2.5 font-extrabold text-fg">
      <span className="grid size-8 place-items-center rounded-lg bg-accent text-accent-ink" aria-hidden="true">
        <Waypoints size={18} />
      </span>
      <span className={compact ? 'sr-only' : 'text-lg'}>StudyMatch</span>
    </span>
  )
}
