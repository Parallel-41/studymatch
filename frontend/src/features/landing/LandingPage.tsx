import { Link } from 'react-router'
import { GraduationCap, MessageSquareText, Network, Users, Waypoints } from 'lucide-react'
import { PageHeader } from '../../components/ui'
import { messages } from '../../i18n/messages'

const STEP_ICONS = [GraduationCap, Waypoints, MessageSquareText]

const LINK_BASE =
  'inline-flex h-10 items-center gap-2 rounded-lg px-4 text-sm font-semibold no-underline transition-colors ' +
  'focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent'

/** First page: what StudyMatch does and where to start. */
export function LandingPage() {
  const { landing } = messages

  return (
    <div className="mx-auto max-w-5xl">
      <PageHeader kicker={landing.kicker} title={landing.title} subtitle={landing.subtitle} />

      <div className="mb-10 flex flex-wrap gap-3">
        <Link to="/contextos" className={`${LINK_BASE} bg-accent text-accent-ink hover:bg-accent-strong`}>
          <Network size={16} aria-hidden="true" />
          {landing.openContexts}
        </Link>
        <Link to="/alunos" className={`${LINK_BASE} border border-line-strong bg-ink-800 text-fg hover:bg-ink-700`}>
          <Users size={16} aria-hidden="true" />
          {landing.openStudents}
        </Link>
      </div>

      <section aria-label={landing.stepsLabel}>
        <ol className="m-0 grid list-none gap-4 p-0 md:grid-cols-3">
          {landing.steps.map((step, index) => {
            const Icon = STEP_ICONS[index]
            return (
              <li key={step.title} className="rounded-xl border border-line bg-ink-900 p-5">
                <span className="mb-3 grid size-10 place-items-center rounded-lg bg-accent-soft text-accent" aria-hidden="true">
                  <Icon size={20} />
                </span>
                <h2 className="m-0 text-base font-bold">{step.title}</h2>
                <p className="m-0 mt-1 text-sm text-muted">{step.text}</p>
              </li>
            )
          })}
        </ol>
      </section>
    </div>
  )
}
