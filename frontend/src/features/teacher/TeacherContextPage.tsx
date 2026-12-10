import { useEffect, useState, type FormEvent } from 'react'
import { ArrowLeft, ArrowRight, Check } from 'lucide-react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../../api/client'
import type { GroupingContext } from '../../api/types'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { PageHeader } from '../../components/ui/PageHeader'
import { messages } from '../../i18n/messages'
import {
  DEMO_CONTEXTS,
  DEMO_CONSTRAINTS,
  DEMO_FORMATIONS,
  ELIGIBLE_STUDENTS,
  type ContextConstraint,
  type ContextState,
  type ConstraintKind,
} from './teacherData'

const copy = messages.teacher
const detail = copy.contextDetail
const stateTone = { DRAFT: 'neutral', READY: 'accent', PUBLISHED: 'ok', CLOSED: 'warn' } as const
const actions: Record<ContextState, { next: ContextState; label: string }[]> = {
  DRAFT: [{ next: 'READY', label: detail.ready }],
  READY: [],
  PUBLISHED: [{ next: 'CLOSED', label: detail.close }, { next: 'READY', label: detail.unpublish }],
  CLOSED: [{ next: 'PUBLISHED', label: detail.reopen }],
}

export function TeacherContextPage() {
  const { contextId } = useParams()
  const navigate = useNavigate()
  const source = DEMO_CONTEXTS.find((item) => item.id === Number(contextId))
  const [context, setContext] = useState(source ?? null)
  const [selectedIds, setSelectedIds] = useState<number[]>(source?.participantIds ?? [])
  const [constraints, setConstraints] = useState<ContextConstraint[]>(DEMO_CONSTRAINTS)
  const [kind, setKind] = useState<ConstraintKind>('TOGETHER')
  const [first, setFirst] = useState('1')
  const [second, setSecond] = useState('2')
  const [saved, setSaved] = useState(false)
  const [updated, setUpdated] = useState(false)

  useEffect(() => {
    let active = true
    void api.groupingContext(Number(contextId)).then((result) => {
      if (!active) return
      const lifecycle = result as GroupingContext & { state?: ContextState; groupSize?: number }
      setContext((current) => ({
        id: result.id,
        name: result.name,
        description: result.description,
        state: lifecycle.state ?? current?.state ?? 'DRAFT',
        groupSize: lifecycle.groupSize ?? current?.groupSize ?? 4,
        participantIds: result.studentIds,
      }))
      setSelectedIds(result.studentIds)
    }).catch(() => {})
    return () => { active = false }
  }, [contextId])

  if (!context) return <Card title={detail.missing}><Link to="/contextos">{detail.back}</Link></Card>

  const formation = DEMO_FORMATIONS.find((item) => item.contextId === context.id)
  const addConstraint = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const pair = [Number(first), Number(second)] as [number, number]
    if (pair[0] !== pair[1]) setConstraints((current) => [...current, { id: Date.now(), kind, studentIds: pair }])
  }
  const nameOf = (id: number) => ELIGIBLE_STUDENTS.find((student) => student.id === id)?.name ?? String(id)

  return (
    <>
      <PageHeader kicker={detail.kicker} title={context.name} subtitle={context.description}
        actions={<Button variant="secondary" icon={ArrowLeft} onClick={() => navigate('/contextos')}>{detail.back}</Button>} />
      <p className="mb-5 rounded-lg border border-warn/40 bg-warn-soft px-4 py-3 text-sm text-warn" role="status">{copy.demoNotice}</p>
      <div className="grid gap-6 xl:grid-cols-2">
        <Card title={detail.settings}>
          <form onSubmit={(event) => { event.preventDefault(); setSaved(true) }} className="grid gap-4">
            <label className="grid gap-1 text-sm font-semibold text-fg">{detail.name}
              <input className="h-10 rounded-lg border border-line-strong bg-ink-800 px-3 text-fg" value={context.name} onChange={(event) => { setContext({ ...context, name: event.target.value }); setSaved(false) }} />
            </label>
            <label className="grid gap-1 text-sm font-semibold text-fg">{detail.description}
              <textarea className="min-h-20 rounded-lg border border-line-strong bg-ink-800 px-3 py-2 text-fg" value={context.description} onChange={(event) => { setContext({ ...context, description: event.target.value }); setSaved(false) }} />
            </label>
            <label className="grid max-w-48 gap-1 text-sm font-semibold text-fg">{detail.groupSize}
              <select className="h-10 rounded-lg border border-line-strong bg-ink-800 px-3 text-fg" value={context.groupSize} onChange={(event) => { setContext({ ...context, groupSize: Number(event.target.value) }); setSaved(false) }}>
                {[4, 5].map((size) => <option key={size} value={size}>{size}</option>)}
              </select>
            </label>
            <div className="flex items-center gap-3"><Button type="submit" icon={Check}>{detail.save}</Button>{saved && <span role="status" className="text-sm text-ok">{detail.saved}</span>}</div>
          </form>
        </Card>
        <Card title={detail.actions} actions={<Badge tone={stateTone[context.state]}>{copy.states[context.state]}</Badge>}>
          <div className="flex flex-wrap gap-2">
            {actions[context.state].map((action) => <Button key={action.next} variant="secondary" onClick={() => { setContext({ ...context, state: action.next }); setUpdated(true) }}>{action.label}</Button>)}
            {formation && <Button icon={ArrowRight} onClick={() => navigate(`/contextos/${context.id}/formacoes/${formation.id}`)}>{detail.formationAction}</Button>}
          </div>
          {updated && <p className="mb-0 mt-3 text-sm text-ok" role="status">{detail.stateUpdated}</p>}
        </Card>
        <Card title={detail.participants} description={detail.participantsHint}>
          <p className="mt-0 text-sm text-muted">{detail.selectedCount}: {selectedIds.length}</p>
          <ul className="m-0 grid list-none gap-2 p-0 sm:grid-cols-2">
            {ELIGIBLE_STUDENTS.map((student) => <li key={student.id}><label className="flex min-h-11 items-center gap-3 rounded-lg border border-line px-3 text-sm text-fg">
              <input type="checkbox" checked={selectedIds.includes(student.id)} onChange={() => setSelectedIds((ids) => ids.includes(student.id) ? ids.filter((id) => id !== student.id) : [...ids, student.id])} />
              <span>{student.name} <span className="text-muted">{student.number}</span></span>
            </label></li>)}
          </ul>
        </Card>
        <Card title={detail.constraints}>
          <form onSubmit={addConstraint} className="grid gap-3 sm:grid-cols-2">
            <label className="grid gap-1 text-sm font-semibold text-fg">{detail.constraintType}
              <select className="h-10 rounded-lg border border-line-strong bg-ink-800 px-3 text-fg" value={kind} onChange={(event) => setKind(event.target.value as ConstraintKind)}>
                <option value="TOGETHER">{detail.together}</option><option value="APART">{detail.apart}</option>
              </select>
            </label>
            {[first, second].map((value, index) => <label key={index} className="grid gap-1 text-sm font-semibold text-fg">
              {index === 0 ? detail.firstStudent : detail.secondStudent}
              <select className="h-10 rounded-lg border border-line-strong bg-ink-800 px-3 text-fg" value={value} onChange={(event) => index === 0 ? setFirst(event.target.value) : setSecond(event.target.value)}>
                {ELIGIBLE_STUDENTS.map((student) => <option key={student.id} value={student.id}>{student.name}</option>)}
              </select>
            </label>)}
            <Button className="sm:col-span-2 sm:justify-self-start">{detail.addConstraint}</Button>
          </form>
          <ul className="mt-4 list-none divide-y divide-line p-0">
            {constraints.length === 0 && <li className="py-3 text-sm text-muted">{detail.noConstraints}</li>}
            {constraints.map((constraint) => <li key={constraint.id} className="flex items-center justify-between gap-3 py-3 text-sm">
              <span><Badge tone={constraint.kind === 'TOGETHER' ? 'accent' : 'warn'}>{detail[constraint.kind === 'TOGETHER' ? 'together' : 'apart']}</Badge> {nameOf(constraint.studentIds[0])} · {nameOf(constraint.studentIds[1])}</span>
              <Button size="sm" variant="ghost" onClick={() => setConstraints((items) => items.filter((item) => item.id !== constraint.id))}>{detail.removeConstraint}</Button>
            </li>)}
          </ul>
        </Card>
      </div>
    </>
  )
}
