import { useQuery } from '@tanstack/react-query'
import { api } from '../../api/client'
import type { EnrolmentStatus } from '../../api/types'
import { EmptyState, ErrorState, LoadingState } from '../../components/AsyncState'
import { Badge, Card, Stat, type BadgeTone } from '../../components/ui'
import { messages } from '../../i18n/messages'
import { useAuth } from '../auth/useAuth'

const STATUS_TONES: Record<EnrolmentStatus, BadgeTone> = {
  ENROLLED: 'accent',
  PASSED: 'ok',
  FAILED: 'bad',
  WITHDRAWN: 'neutral',
}

/** The student's own trajectory (#176), read only: the admin changes enrolments and attempts through the API (#230). */
export function StudentTrajectory() {
  const auth = useAuth()
  const studentId = auth.status === 'signedIn' ? auth.user.studentId : null
  const { studentArea } = messages
  const copy = studentArea.trajectory

  const query = useQuery({
    queryKey: ['student', studentId, 'trajectory'],
    queryFn: () => api.studentTrajectory(studentId!),
    enabled: studentId !== null,
  })

  if (studentId === null) {
    return (
      <div className="rounded-xl border border-bad/40 bg-bad-soft p-4 text-sm text-bad" role="alert">
        {studentArea.noStudentLinked}
      </div>
    )
  }
  if (query.isLoading) return <LoadingState message={studentArea.loading} />
  if (query.isError) return <ErrorState error={query.error} onRetry={() => void query.refetch()} />

  const { summary, years } = query.data!
  return (
    <div className="flex flex-col gap-6">
      <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
        <Stat label={copy.completedEcts} value={summary.completedEcts} />
        <Stat
          label={copy.weightedAverage}
          value={summary.weightedAverage === null ? '—' : summary.weightedAverage.toFixed(1).replace('.', ',')}
        />
        <Stat label={copy.passedUnits} value={summary.passedUnits} />
        <Stat label={copy.inProgressUnits} value={summary.inProgressUnits} />
      </div>

      {years.length === 0 && <EmptyState message={copy.empty} />}

      {years.map((year) => (
        <Card key={year.academicYear} title={year.academicYear}>
          {year.semesters.map((semester) => (
            <div key={semester.semester} className="mt-4 overflow-x-auto first:mt-0">
              <table className="w-full border-collapse text-left text-sm">
                <caption className="pb-2 text-left text-sm font-bold text-fg">
                  {copy.semester(semester.semester)}
                </caption>
                <thead>
                  <tr className="border-b border-line text-xs uppercase text-muted">
                    <th className="py-2.5 pr-4">{copy.courseUnit}</th>
                    <th className="py-2.5 pr-4">{copy.ects}</th>
                    <th className="py-2.5 pr-4">{copy.status}</th>
                    <th className="py-2.5 pr-4">{copy.finalGrade}</th>
                    <th className="py-2.5">{copy.attempts}</th>
                  </tr>
                </thead>
                <tbody>
                  {semester.enrolments.map((enrolment) => (
                    <tr key={enrolment.id} className="border-b border-line/60 text-fg">
                      <td className="py-2.5 pr-4">
                        {enrolment.courseUnitCode} · {enrolment.courseUnitName}
                      </td>
                      <td className="py-2.5 pr-4">{enrolment.ects}</td>
                      <td className="py-2.5 pr-4">
                        <Badge tone={STATUS_TONES[enrolment.status]}>{copy.statuses[enrolment.status]}</Badge>
                      </td>
                      <td className="py-2.5 pr-4">{enrolment.finalGrade ?? '—'}</td>
                      <td className="py-2.5">
                        {enrolment.attempts.length === 0
                          ? copy.noAttempts
                          : enrolment.attempts
                              .map((a) => `${copy.seasons[a.season]} ${a.grade ?? '—'}`)
                              .join(' · ')}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ))}
        </Card>
      ))}
    </div>
  )
}
