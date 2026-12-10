import { Link } from 'react-router'
import { GraduationCap, LayoutDashboard, LogIn, MessageSquareText, Network, Users, Waypoints } from 'lucide-react'
import type { Role } from '../../api/session'
import { PAGE_ROLES } from '../../app/navigation'
import { PageHeader } from '../../components/ui'
import { messages } from '../../i18n/messages'
import { useAuth } from '../auth/useAuth'

const STEP_ICONS = [GraduationCap, Waypoints, MessageSquareText]

const LINK_BASE =
  'inline-flex h-10 items-center gap-2 rounded-lg px-4 text-sm font-semibold no-underline transition-colors ' +
  'focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent'

const PRIMARY = `${LINK_BASE} bg-accent text-accent-ink hover:bg-accent-strong`

/** First page: what StudyMatch does and where to start (sign in, or the pages of the signed-in role). */
export function LandingPage() {
  const { landing } = messages
  const auth = useAuth()
  const role = auth.status === 'signedIn' ? auth.user.role : undefined
  const canOpen = (roles: readonly Role[]) => role !== undefined && roles.includes(role)

  return (
    <div className="mx-auto max-w-5xl">
      <PageHeader kicker={landing.kicker} title={landing.title} subtitle={landing.subtitle} />

      <div className="mb-10 flex flex-wrap gap-3">
        {auth.status === 'signedOut' && (
          <Link to="/entrar" className={PRIMARY}>
            <LogIn size={16} aria-hidden="true" />
            {messages.auth.signIn}
          </Link>
        )}
        {canOpen(PAGE_ROLES.studentArea) && (
          <Link to="/painel" className={PRIMARY}>
            <LayoutDashboard size={16} aria-hidden="true" />
            {landing.openStudentArea}
          </Link>
        )}
        {canOpen(PAGE_ROLES.contexts) && (
          <Link to="/contextos" className={PRIMARY}>
            <Network size={16} aria-hidden="true" />
            {landing.openContexts}
          </Link>
        )}
        {canOpen(PAGE_ROLES.students) && (
          <Link to="/alunos" className={PRIMARY}>
            <Users size={16} aria-hidden="true" />
            {landing.openStudents}
          </Link>
        )}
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
