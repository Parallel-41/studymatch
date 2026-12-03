import type { GroupingContext } from '../../api/types'

 type Props = { contexts: GroupingContext[] }

export function TeacherDashboard({ contexts }: Props) {
  const latest = [...contexts].sort((a, b) =>
    new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())[0]

  const participantCount = contexts.reduce((total, context) => total + context.studentIds.length, 0)

  return (
    <section className="teacher-dashboard" aria-label="Teacher dashboard">
      <article>
        <span>Contexts</span>
        <strong>{contexts.length}</strong>
      </article>
      <article>
        <span>Participants assigned</span>
        <strong>{participantCount}</strong>
      </article>
      <article>
        <span>Latest context</span>
        <strong>{latest?.name ?? 'None yet'}</strong>
      </article>
    </section>
  )
}

export default TeacherDashboard
