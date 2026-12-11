import { Link } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { Award, CheckCircle2, Layers, Radar, SlidersHorizontal } from 'lucide-react'
import { api } from '../../api/client'
import { Badge, Card, Stat } from '../../components/ui'
import { messages } from '../../i18n/messages'
import { useAuth } from '../auth/useAuth'
import {
  AREA_ORDER,
  areaColor,
  areaLabel,
  confidenceFromScore,
  confidenceText,
  confidenceTone,
  isAreaCode,
} from './areaMeta'

const LINK_PRIMARY =
  'inline-flex h-10 items-center gap-2 rounded-lg bg-accent px-4 text-sm font-semibold text-accent-ink no-underline hover:bg-accent-strong'

const LINK_SECONDARY =
  'inline-flex h-10 items-center gap-2 rounded-lg border border-line-strong bg-ink-800 px-4 text-sm font-semibold text-fg no-underline hover:bg-ink-700'

export function StudentDashboard() {
  const auth = useAuth()
  const studentId = auth.status === 'signedIn' ? auth.user.studentId : null
  const { studentArea } = messages
  const copy = studentArea.dashboard

  const profileQuery = useQuery({
    queryKey: ['student', studentId, 'profile'],
    queryFn: () => api.studentProfile(studentId!),
    enabled: studentId !== null,
  })

  const assessmentQuery = useQuery({
    queryKey: ['student', studentId, 'self-assessment'],
    queryFn: () => api.getSelfAssessment(studentId!),
    enabled: studentId !== null,
  })

  if (studentId === null) {
    return (
      <div className="rounded-xl border border-bad/40 bg-bad-soft p-4 text-sm text-bad" role="alert">
        {studentArea.noStudentLinked}
      </div>
    )
  }

  if (profileQuery.isLoading || assessmentQuery.isLoading) {
    return (
      <p className="text-sm text-muted" role="status">
        {studentArea.loading}
      </p>
    )
  }

  if (profileQuery.isError || !profileQuery.data) {
    return (
      <div className="rounded-xl border border-bad/40 bg-bad-soft p-4 text-sm text-bad" role="alert">
        {profileQuery.error instanceof Error ? profileQuery.error.message : studentArea.loadError}
      </div>
    )
  }

  const profile = profileQuery.data
  const filledAssessmentCount = assessmentQuery.data
    ? AREA_ORDER.filter((code) => assessmentQuery.data.levels[code] !== undefined).length
    : 0

  const areasWithLevel = profile.areas.filter((area) => area.level !== null)
  const averageLevel =
    areasWithLevel.length > 0
      ? Math.round((areasWithLevel.reduce((sum, area) => sum + (area.level ?? 0), 0) / areasWithLevel.length) * 10) / 10
      : null

  const guidanceMessage =
    areasWithLevel.length === 0
      ? copy.coldStartNotice
      : filledAssessmentCount < AREA_ORDER.length
        ? copy.partialSelfAssessmentNotice
        : copy.completeNotice

  return (
    <div className="flex flex-col gap-6">
      <div className="grid gap-4 sm:grid-cols-3">
        <Stat
          label={copy.averageLevel}
          value={averageLevel !== null ? `${averageLevel} / 100` : studentArea.noData}
          hint={copy.averageHint}
          icon={Award}
        />
        <Stat
          label={copy.areasWithData}
          value={`${areasWithLevel.length} / ${AREA_ORDER.length}`}
          hint={copy.areasHint}
          icon={Layers}
        />
        <Stat
          label={copy.selfAssessmentCount}
          value={`${filledAssessmentCount} / ${AREA_ORDER.length}`}
          hint={copy.selfAssessmentHint}
          icon={CheckCircle2}
        />
      </div>

      <Card
        title={copy.profileSummaryTitle}
        description={copy.profileSummaryDescription}
        actions={
          <div className="flex flex-wrap gap-2">
            <Link to="/perfil" className={LINK_SECONDARY}>
              <Radar size={16} aria-hidden="true" />
              {copy.openProfile}
            </Link>
            <Link to="/autoavaliacao" className={LINK_PRIMARY}>
              <SlidersHorizontal size={16} aria-hidden="true" />
              {copy.openSelfAssessment}
            </Link>
          </div>
        }
      >
        <ul className="m-0 grid list-none gap-3 p-0 sm:grid-cols-2 lg:grid-cols-3">
          {profile.areas.map((area) => {
            const conf = confidenceFromScore(area.level, area.confidence)
            const width = area.level !== null ? Math.max(4, Math.min(100, area.level)) : 0
            return (
              <li key={area.code} className="rounded-lg border border-line bg-ink-850 p-3.5">
                <div className="flex items-center justify-between gap-2">
                  {isAreaCode(area.code) ? (
                    <Badge area={area.code}>{areaLabel(area.code, area.name)}</Badge>
                  ) : (
                    <Badge>{areaLabel(area.code, area.name)}</Badge>
                  )}
                  <Badge tone={confidenceTone(conf)}>{confidenceText(conf)}</Badge>
                </div>
                <p className="m-0 mt-3 text-xl font-extrabold text-fg">
                  {area.level !== null ? `${area.level}` : studentArea.noData}
                  {area.level !== null && <span className="text-xs font-normal text-muted"> / 100</span>}
                </p>
                <div className="mt-2 h-2 w-full overflow-hidden rounded-full bg-ink-800" aria-hidden="true">
                  <div
                    className="h-full rounded-full transition-all"
                    style={{ width: `${width}%`, backgroundColor: areaColor(area.code) }}
                  />
                </div>
              </li>
            )
          })}
        </ul>
      </Card>

      <Card title={copy.nextStepsTitle} description={copy.nextStepsDescription}>
        <p className="m-0 text-sm text-muted">{guidanceMessage}</p>
      </Card>
    </div>
  )
}
