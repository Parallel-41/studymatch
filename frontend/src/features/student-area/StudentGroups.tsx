import { useQuery } from '@tanstack/react-query'
import { api } from '../../api/client'
import { Badge, Card } from '../../components/ui'
import { messages } from '../../i18n/messages'
import { useAuth } from '../auth/useAuth'
import { PeerReviewForm } from './PeerReviewForm'

const formatDate = (iso: string) => new Intl.DateTimeFormat('pt-PT', { dateStyle: 'long' }).format(new Date(iso))

/** "My groups" (#182): the student's group in every published or closed context (#192), and the peer reviews (#178). */
export function StudentGroups() {
  const auth = useAuth()
  const studentId = auth.status === 'signedIn' ? auth.user.studentId : null
  const { studentArea } = messages
  const copy = studentArea.groups

  const groupsQuery = useQuery({
    queryKey: ['student', studentId, 'groups'],
    queryFn: () => api.studentGroups(studentId!),
    enabled: studentId !== null,
  })

  const reviewsQuery = useQuery({
    queryKey: ['student', studentId, 'peer-reviews'],
    queryFn: () => api.peerReviews(studentId!),
    enabled: studentId !== null,
  })

  if (studentId === null) {
    return (
      <div className="rounded-xl border border-bad/40 bg-bad-soft p-4 text-sm text-bad" role="alert">
        {studentArea.noStudentLinked}
      </div>
    )
  }

  if (groupsQuery.isLoading) {
    return (
      <p className="text-sm text-muted" role="status">
        {studentArea.loading}
      </p>
    )
  }

  if (groupsQuery.isError) {
    return (
      <div className="rounded-xl border border-bad/40 bg-bad-soft p-4 text-sm text-bad" role="alert">
        {groupsQuery.error instanceof Error ? groupsQuery.error.message : studentArea.loadError}
      </div>
    )
  }

  const groups = groupsQuery.data ?? []
  const scoreGiven = (formationId: number, mateId: number) =>
    reviewsQuery.data?.find((review) => review.formationId === formationId && review.revieweeId === mateId)?.score
  if (groups.length === 0) {
    return (
      <Card title={copy.empty}>
        <p className="m-0 text-sm text-muted">{copy.emptyHint}</p>
      </Card>
    )
  }

  return (
    <div className="flex flex-col gap-6">
      {groups.map((line) => (
        <Card
          key={line.contextId}
          title={line.contextName}
          description={`${copy.group} ${line.groupNumber} · ${copy.acceptedOn} ${formatDate(line.acceptedAt)}`}
          actions={
            <Badge tone={line.contextStatus === 'PUBLISHED' ? 'ok' : 'neutral'}>
              {copy.status[line.contextStatus]}
            </Badge>
          }
        >
          <div className="grid gap-5 md:grid-cols-2">
            <div>
              <h3 className="m-0 text-sm font-bold text-fg">{copy.members}</h3>
              <ul className="m-0 mt-2 flex list-none flex-col gap-2 p-0">
                {line.members.map((mate) => {
                  const given = scoreGiven(line.formationId, mate.studentId)
                  const canReview =
                    mate.studentId !== studentId && line.contextStatus === 'PUBLISHED' && reviewsQuery.isSuccess
                  return (
                    <li key={mate.studentId} className="rounded-lg border border-line bg-ink-850 px-3 py-2 text-sm">
                      <div className="flex items-center justify-between gap-2">
                        <span>
                          {mate.name} <span className="text-muted">· {mate.number}</span>
                        </span>
                        {mate.studentId === studentId && <Badge tone="accent">{copy.you}</Badge>}
                        {canReview && given !== undefined && (
                          <Badge tone="ok">{`${copy.review.done} · ${given}/5`}</Badge>
                        )}
                      </div>
                      {canReview && given === undefined && (
                        <PeerReviewForm studentId={studentId} formationId={line.formationId} mate={mate} />
                      )}
                    </li>
                  )
                })}
              </ul>
              {line.contextStatus !== 'PUBLISHED' && <p className="m-0 mt-2 text-xs text-faint">{copy.review.closed}</p>}
            </div>
            <div className="flex flex-col gap-4">
              <div>
                <h3 className="m-0 text-sm font-bold text-fg">{copy.aboutGroup}</h3>
                <p className="m-0 mt-1 text-sm text-muted">{line.groupExplanation}</p>
              </div>
              <div>
                <h3 className="m-0 text-sm font-bold text-fg">{copy.whyMe}</h3>
                <p className="m-0 mt-1 text-sm text-muted">{line.explanation}</p>
              </div>
            </div>
          </div>
        </Card>
      ))}
    </div>
  )
}
