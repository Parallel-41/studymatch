import { useEffect, useState } from 'react'
import { ArrowRight } from 'lucide-react'
import { Link } from 'react-router'
import type { GroupingContext, GroupGenerationHistoryItem } from '../../api/types'
import { api } from '../../api/client'
import { Badge } from '../../components/ui/Badge'
import { Card } from '../../components/ui/Card'
import { PageHeader } from '../../components/ui/PageHeader'
import { Stat } from '../../components/ui/Stat'
import { messages } from '../../i18n/messages'

const copy = messages.teacher
type ContextState = GroupingContext['status']
type RecentGeneration = GroupGenerationHistoryItem & { contextName: string; contextId: number }

export function TeacherDashboardPage() {
  const [contexts, setContexts] = useState<GroupingContext[]>([])
  const [recent, setRecent] = useState<RecentGeneration[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let active = true
    api.groupingContexts()
      .then(async (items) => {
        if (!active) return
        setContexts(items)
        const histories = await Promise.all(items.map(async (context) => {
          try {
            const generations = await api.groupGenerations(context.id)
            return generations.map((generation) => ({ ...generation, contextName: context.name, contextId: context.id }))
          } catch {
            return []
          }
        }))
        if (active) setRecent(histories.flat().sort((a, b) => b.generatedAt.localeCompare(a.generatedAt)).slice(0, 5))
        setError(null)
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : 'Unable to load contexts.')
      })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [])

  const counts: Record<ContextState, number> = { DRAFT: 0, READY: 0, PUBLISHED: 0, CLOSED: 0 }
  for (const context of contexts) counts[context.status] += 1

  return (
    <>
      <PageHeader kicker={copy.kicker} title={copy.title} subtitle={copy.subtitle} />
      {loading ? <p role="status">{copy.contextsLoading}</p> : null}
      {error ? <p className="rounded-lg border border-warn/40 bg-warn-soft px-4 py-3 text-sm text-warn" role="alert">{error}</p> : null}
      {!loading && !error && contexts.length === 0 ? <p>No contexts yet.</p> : null}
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
                  <span className="flex shrink-0 items-center gap-3"><Badge tone="neutral">{copy.states[context.status]}</Badge><ArrowRight size={16} aria-hidden="true" /></span>
                </Link>
              </li>
            ))}
          </ul>
        </Card>
        <Card title={copy.latest} description={copy.latestDescription}>
          <ul className="m-0 list-none divide-y divide-line p-0">
            {recent.map((generation) => (
              <li key={`${generation.contextName}-${generation.id}`}>
                <Link to={`/contextos/${generation.contextId}`} className="flex min-h-16 items-center justify-between gap-3 py-3 text-fg no-underline hover:text-accent">
                  <span><strong className="block">{generation.contextName}</strong><span className="text-sm text-muted">{generation.groupCount} groups · score {generation.score.toFixed(1)}</span></span>
                  <ArrowRight size={16} aria-hidden="true" />
                </Link>
              </li>
            ))}
            {recent.length === 0 && !loading ? <li className="py-3 text-sm text-muted">No generations yet.</li> : null}
          </ul>
        </Card>
      </div>
    </>
  )
}
