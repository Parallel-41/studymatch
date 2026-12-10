import { useState } from 'react'
import { ArrowLeft, ArrowRight, Check, Users } from 'lucide-react'
import { useNavigate, useParams } from 'react-router'
import type { AreaCode } from '../../api/types'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { PageHeader } from '../../components/ui/PageHeader'
import { Stat } from '../../components/ui/Stat'
import { messages } from '../../i18n/messages'
import { DEMO_CONTEXTS, DEMO_FORMATION_GROUPS, type FormationGroup } from './teacherData'

const copy = messages.teacher.formation

function coverage(groups: FormationGroup[]) {
  if (!groups.length) return 0
  return Math.round(groups.reduce((total, group) => total + new Set(group.members.flatMap((member) => member.areas)).size / 6, 0) / groups.length * 100)
}

export function FormationBoardPage() {
  const { contextId, formationId } = useParams()
  const navigate = useNavigate()
  const [groups, setGroups] = useState(() => DEMO_FORMATION_GROUPS.map((group) => ({ ...group, members: [...group.members] })))
  const [studentId, setStudentId] = useState('')
  const [destinationId, setDestinationId] = useState('')
  const [accepted, setAccepted] = useState(false)
  const selectedGroup = groups.find((group) => group.members.some((member) => String(member.id) === studentId))
  const destinations = groups.filter((group) => group.id !== selectedGroup?.id)
  const score = coverage(groups)

  const moveStudent = () => {
    const target = Number(destinationId)
    if (!studentId || !target || !destinations.some((group) => group.id === target)) return
    setGroups((current) => {
      let moving = undefined as (typeof current)[number]['members'][number] | undefined
      const updated = current.map((group) => ({
        ...group,
        members: group.members.filter((member) => {
          if (String(member.id) !== studentId) return true
          moving = member
          return false
        }),
      }))
      return moving ? updated.map((group) => group.id === target ? { ...group, members: [...group.members, moving!] } : group) : current
    })
    setStudentId('')
    setDestinationId('')
  }

  return (
    <>
      <PageHeader kicker={copy.kicker} title={`${copy.title} ${formationId ?? ''}`.trim()}
        subtitle={DEMO_CONTEXTS.find((context) => context.id === Number(contextId))?.name}
        actions={<Button variant="secondary" icon={ArrowLeft} onClick={() => navigate(`/contextos/${contextId}`)}>{copy.back}</Button>} />
      <p className="mb-5 rounded-lg border border-warn/40 bg-warn-soft px-4 py-3 text-sm text-warn" role="status">{messages.teacher.demoNotice}</p>
      <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_18rem]">
        <div className="grid gap-4 sm:grid-cols-2">
          {groups.map((group) => (
            <Card key={group.id} title={`${copy.group} ${group.number}`} description={`${group.members.length} ${copy.participants}`}>
              <ul aria-label={`${copy.group} ${group.number}`} className="m-0 list-none divide-y divide-line p-0">
                {group.members.map((member) => <li key={member.id} className="py-3">
                  <strong className="block text-sm">{member.name}</strong><span className="text-xs text-muted">{member.number}</span>
                  <div className="mt-2 flex flex-wrap gap-1.5">{member.areas.map((area: AreaCode) => <Badge key={area} area={area}>{copy.areaNames[area]}</Badge>)}</div>
                </li>)}
                {!group.members.length && <li className="py-3 text-sm text-muted">{copy.emptyGroup}</li>}
              </ul>
            </Card>
          ))}
        </div>
        <aside className="grid content-start gap-4">
          <Stat label={copy.score} value={`${score}%`} hint={copy.scoreHint} icon={Users} />
          <Card title={copy.explanation}><p className="m-0 text-sm text-muted">{score >= 65 ? copy.strongCoverage : copy.lowCoverage}</p></Card>
          <Card title={copy.moveTitle}>
            <div className="grid gap-3">
              <label className="grid gap-1 text-sm font-semibold text-fg">{copy.studentToMove}
                <select className="h-10 min-w-0 rounded-lg border border-line-strong bg-ink-800 px-2 text-fg" value={studentId} onChange={(event) => { setStudentId(event.target.value); setDestinationId('') }}>
                  <option value="">—</option>{groups.flatMap((group) => group.members).map((student) => <option key={student.id} value={student.id}>{student.name}</option>)}
                </select>
              </label>
              <label className="grid gap-1 text-sm font-semibold text-fg">{copy.destination}
                <select className="h-10 min-w-0 rounded-lg border border-line-strong bg-ink-800 px-2 text-fg" value={destinationId} onChange={(event) => setDestinationId(event.target.value)}>
                  <option value="">—</option>{destinations.map((group) => <option key={group.id} value={group.id}>{copy.group} {group.number}</option>)}
                </select>
              </label>
              <Button icon={ArrowRight} disabled={!studentId || !destinationId || accepted} onClick={moveStudent}>{copy.move}</Button>
            </div>
          </Card>
          <Button icon={Check} disabled={accepted} onClick={() => setAccepted(true)}>{accepted ? copy.acceptedState : copy.accept}</Button>
          {accepted && <p className="m-0 text-sm text-ok" role="status">{copy.accepted}</p>}
        </aside>
      </div>
    </>
  )
}
