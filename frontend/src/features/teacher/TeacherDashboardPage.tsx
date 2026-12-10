import { useEffect, useState } from 'react'
import { ArrowRight } from 'lucide-react'
import { Link } from 'react-router'
import type { GroupingContext } from '../../api/types'
import { api } from '../../api/client'
import { Badge } from '../../components/ui/Badge'
import { Card } from '../../components/ui/Card'
import { PageHeader } from '../../components/ui/PageHeader'
import { Stat } from '../../components/ui/Stat'
import { messages } from '../../i18n/messages'
import { DEMO_CONTEXTS, DEMO_FORMATIONS, type ContextState } from './teacherData'

const copy = messages.teacher
const tone = { DRAFT: 'neutral', READY: 'accent', PUBLISHED: 'ok', CLOSED: 'warn' } as const

function fromApi(context: GroupingContext) {
  const demo = DEMO_CONTEXTS.find((item) => item.id === context.id)
  const lifecycle = context as GroupingContext & { state?: ContextState; groupSize?: number }
  return {
    id: context.id,
    name: context.name,
    description: context.description,
    state: lifecycle.state ?? demo?.state ?? 'DRAFT',
    groupSize: lifecycle.groupSize ?? demo?.groupSize ?? 4,
    participantIds: context.studentIds,
  }
}

export function TeacherDashboardPage() {
  const [contexts, setContexts] = useState(DEMO_CONTEXTS)

  useEffect(() => {
    let active = true
    void api.groupingContexts()
      .then((items) => { if (active) setContexts(items.map(fromApi)) })
      .catch(() => { if (active) setContexts(DEMO_CONTEXTS) })
    return () => { active = false }
  }, [])

  const counts = contexts.reduce<Record<ContextState, number>>((result, context) => {
    result[context.state] += 1
    return result
  }, { DRAFT: 0, READY: 0, PUBLISHED: 0, CLOSED: 0 })

  return (
    <>
      <PageHeader kicker={copy.kicker} title={copy.title} subtitle={copy.subtitle} />
      <p className="mb-5 rounded-lg border border-warn/40 bg-warn-soft px-4 py-3 text-sm text-warn" role="status">{copy.demoNotice}</p>
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        {(['DRAFT', 'READY', 'PUBLISHED', 'CLOSED'] as const).map((state) => (
          <Stat key={state} label={copy.stats[state]} value={counts[state]} />
        ))}
      </div>
      <div className="mt-6 grid gap-6 xl:grid-cols-[1.35fr_1fr]">
        <Card title={copy.contextList} description={copy.contextListDescription}>
          <ul className="m-0 list-none divide-y divide-line p-0">
            {contexts.map((context) => (
              <li key={context.id}>
                <Link to={`/contextos/${context.id}`} className="flex min-h-16 items-center justify-between gap-4 py-3 text-fg no-underline hover:text-accent">
                  <span className="min-w-0"><strong className="block truncate">{context.name}</strong><span className="block truncate text-sm text-muted">{context.description}</span></span>
                  <span className="flex shrink-0 items-center gap-3"><Badge tone={tone[context.state]}>{copy.states[context.state]}</Badge><ArrowRight size={16} aria-hidden="true" /></span>
                </Link>
              </li>
            ))}
          </ul>
        </Card>
        <Card title={copy.latest} description={copy.latestDescription}>
          <ul className="m-0 list-none divide-y divide-line p-0">
            {DEMO_FORMATIONS.map((formation) => (
              <li key={formation.id}>
                <Link to={`/contextos/${formation.contextId}/formacoes/${formation.id}`} className="flex min-h-16 items-center justify-between gap-3 py-3 text-fg no-underline hover:text-accent">
                  <span><strong className="block">{formation.name}</strong><span className="text-sm text-muted">{contexts.find((context) => context.id === formation.contextId)?.name}</span></span>
                  <ArrowRight size={16} aria-hidden="true" />
                </Link>
              </li>
            ))}
          </ul>
        </Card>
      </div>
    </>
  )
}
