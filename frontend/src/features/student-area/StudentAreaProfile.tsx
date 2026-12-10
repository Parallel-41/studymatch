import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { PolarAngleAxis, PolarGrid, PolarRadiusAxis, Radar, RadarChart, ResponsiveContainer, Tooltip } from 'recharts'
import { api } from '../../api/client'
import type { ProfileArea } from '../../api/types'
import { Badge, Button, Card } from '../../components/ui'
import { messages } from '../../i18n/messages'
import { useAuth } from '../auth/useAuth'
import {
  areaColor,
  areaLabel,
  confidenceFromScore,
  confidenceText,
  confidenceTone,
  isAreaCode,
} from './areaMeta'

type RadarDatum = {
  code: string
  area: string
  level: number
  color: string
}

function AreaRadarDot(props: { cx?: number; cy?: number; payload?: RadarDatum }) {
  const { cx, cy, payload } = props
  if (cx === undefined || cy === undefined || !payload) {
    return null
  }
  return <circle cx={cx} cy={cy} r={5} fill={payload.color} stroke="#060b18" strokeWidth={2} />
}

function ProfileAreaRadar({ areas }: { areas: ProfileArea[] }) {
  const { studentArea } = messages
  const copy = studentArea.profile
  const available = areas.filter((area) => area.level !== null)
  const missing = areas.filter((area) => area.level === null)

  if (available.length < 3) {
    return (
      <Card title={copy.radarTitle} description={copy.radarDescription}>
        <p className="m-0 text-sm text-muted" role="status">
          {copy.radarNotEnoughData}
        </p>
        {missing.length > 0 && (
          <p className="m-0 mt-2 text-xs text-faint">
            {copy.radarMissingAreas} {missing.map((area) => areaLabel(area.code, area.name)).join(', ')}
          </p>
        )}
      </Card>
    )
  }

  const data: RadarDatum[] = available.map((area) => ({
    code: area.code,
    area: areaLabel(area.code, area.name),
    level: Math.max(0, Math.min(100, area.level ?? 0)),
    color: areaColor(area.code),
  }))

  return (
    <Card title={copy.radarTitle} description={copy.radarDescription}>
      <div className="h-72 w-full" role="img" aria-label={copy.radarAriaLabel}>
        <ResponsiveContainer width="100%" height="100%">
          <RadarChart data={data} outerRadius="72%">
            <PolarGrid stroke="#2b3b5e" />
            <PolarAngleAxis dataKey="area" tick={{ fill: '#e8eef8', fontSize: 12 }} />
            <PolarRadiusAxis angle={90} domain={[0, 100]} tick={{ fill: '#93a0b8', fontSize: 10 }} />
            <Radar
              name={copy.profileLevel}
              dataKey="level"
              stroke="#19b6f0"
              fill="#19b6f0"
              fillOpacity={0.22}
              dot={<AreaRadarDot />}
            />
            <Tooltip
              contentStyle={{
                backgroundColor: '#0e1729',
                borderColor: '#2b3b5e',
                borderRadius: '8px',
                color: '#e8eef8',
              }}
            />
          </RadarChart>
        </ResponsiveContainer>
      </div>

      <ul className="m-0 mt-3 flex flex-wrap gap-2 p-0">
        {areas.map((area) => (
          <li key={area.code} className="list-none">
            {isAreaCode(area.code) ? (
              <Badge area={area.code}>
                {areaLabel(area.code, area.name)}:{' '}
                {area.level !== null ? area.level : studentArea.noData}
              </Badge>
            ) : (
              <Badge>
                {areaLabel(area.code, area.name)}:{' '}
                {area.level !== null ? area.level : studentArea.noData}
              </Badge>
            )}
          </li>
        ))}
      </ul>
    </Card>
  )
}

export function StudentAreaProfile() {
  const auth = useAuth()
  const studentId = auth.status === 'signedIn' ? auth.user.studentId : null
  const [selectedCode, setSelectedCode] = useState<string | null>(null)
  const { studentArea } = messages
  const copy = studentArea.profile

  const profileQuery = useQuery({
    queryKey: ['student', studentId, 'profile'],
    queryFn: () => api.studentProfile(studentId!),
    enabled: studentId !== null,
  })

  const explanationQuery = useQuery({
    queryKey: ['student', studentId, 'explanation', selectedCode],
    queryFn: () => api.competencyExplanation(studentId!, selectedCode!),
    enabled: studentId !== null && selectedCode !== null,
  })

  if (studentId === null) {
    return (
      <div className="rounded-xl border border-bad/40 bg-bad-soft p-4 text-sm text-bad" role="alert">
        {studentArea.noStudentLinked}
      </div>
    )
  }

  if (profileQuery.isLoading) {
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
  const selectedCompetency = profile.competencies.find((c) => c.code === selectedCode)

  const toggleExplanation = (code: string) => {
    setSelectedCode((current) => (current === code ? null : code))
  }

  return (
    <div className="flex flex-col gap-6">
      <div className="grid gap-6 lg:grid-cols-2">
        <ProfileAreaRadar areas={profile.areas} />

        <Card title={copy.barsTitle} description={copy.barsDescription}>
          <ul className="m-0 flex list-none flex-col gap-4 p-0">
            {profile.areas.map((area) => {
              const conf = confidenceFromScore(area.level, area.confidence)
              const width = area.level !== null ? Math.max(4, Math.min(100, area.level)) : 0
              const confidencePct = area.confidence !== undefined ? Math.round(area.confidence * 100) : null
              return (
                <li key={area.code} className="rounded-lg border border-line bg-ink-850 p-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <span
                        className="inline-block size-2.5 rounded-full"
                        style={{ backgroundColor: areaColor(area.code) }}
                        aria-hidden="true"
                      />
                      <span className="text-sm font-semibold text-fg">{areaLabel(area.code, area.name)}</span>
                    </div>
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-bold text-fg">
                        {area.level !== null ? `${area.level} / 100` : studentArea.noData}
                      </span>
                      <Badge tone={confidenceTone(conf)}>
                        {confidenceText(conf)}
                        {confidencePct !== null ? ` (${confidencePct}%)` : ''}
                      </Badge>
                    </div>
                  </div>
                  <div className="mt-2 h-2.5 w-full overflow-hidden rounded-full bg-ink-800" aria-hidden="true">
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
      </div>

      <Card title={copy.competenciesTitle} description={copy.competenciesDescription}>
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-left text-sm" aria-label={copy.competenciesTitle}>
            <thead>
              <tr className="border-b border-line text-xs uppercase text-muted">
                <th className="py-2.5 pr-4">{copy.tableHeaders.competency}</th>
                <th className="py-2.5 pr-4">{copy.tableHeaders.area}</th>
                <th className="py-2.5 pr-4">{copy.tableHeaders.level}</th>
                <th className="py-2.5 pr-4">{copy.tableHeaders.confidence}</th>
                <th className="py-2.5 text-right">{copy.tableHeaders.action}</th>
              </tr>
            </thead>
            <tbody>
              {profile.competencies.map((competency) => {
                const isExpanded = selectedCode === competency.code
                return (
                  <tr key={competency.code} className="border-b border-line/60">
                    <td className="py-3 pr-4 font-semibold text-fg">{competency.name}</td>
                    <td className="py-3 pr-4">
                      {isAreaCode(competency.areaCode) ? (
                        <Badge area={competency.areaCode}>{areaLabel(competency.areaCode)}</Badge>
                      ) : (
                        <Badge>{areaLabel(competency.areaCode)}</Badge>
                      )}
                    </td>
                    <td className="py-3 pr-4 font-semibold text-fg">
                      {competency.level !== null ? `${competency.level}` : studentArea.noData}
                    </td>
                    <td className="py-3 pr-4">
                      <Badge tone={confidenceTone(competency.confidence)}>
                        {confidenceText(competency.confidence)}
                      </Badge>
                    </td>
                    <td className="py-3 text-right">
                      <Button
                        type="button"
                        size="sm"
                        variant={isExpanded ? 'secondary' : 'ghost'}
                        aria-expanded={isExpanded}
                        onClick={() => toggleExplanation(competency.code)}
                      >
                        {isExpanded ? copy.hideExplanationButton : copy.explainButton}
                      </Button>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      </Card>

      {selectedCompetency && (
        <Card title={`${copy.explanationTitle} ${selectedCompetency.name}`}>
          {explanationQuery.isLoading && (
            <p className="m-0 text-sm text-muted" role="status">
              {copy.explanationLoading}
            </p>
          )}
          {explanationQuery.isError && (
            <div className="rounded-lg border border-bad/40 bg-bad-soft p-3 text-sm text-bad" role="alert">
              {explanationQuery.error instanceof Error ? explanationQuery.error.message : copy.explanationError}
            </div>
          )}
          {explanationQuery.data && (
            <div className="flex flex-col gap-4">
              <div className="flex flex-wrap items-center gap-6">
                <div>
                  <span className="text-xs uppercase text-muted">{copy.profileLevel}</span>
                  <p className="m-0 text-2xl font-extrabold text-fg">{explanationQuery.data.level}</p>
                </div>
                <div className="min-w-48 flex-1">
                  <div className="flex items-center justify-between text-xs text-muted">
                    <span>{copy.selfAssessmentShare}</span>
                    <strong className="text-fg">{explanationQuery.data.selfAssessmentShare}%</strong>
                  </div>
                  <div className="mt-1.5 h-2 w-full overflow-hidden rounded-full bg-ink-800" aria-hidden="true">
                    <div
                      className="h-full rounded-full bg-accent"
                      style={{
                        width: `${Math.max(0, Math.min(100, explanationQuery.data.selfAssessmentShare))}%`,
                      }}
                    />
                  </div>
                </div>
              </div>

              {explanationQuery.data.contributions.length === 0 ? (
                <p className="m-0 text-sm text-muted">{copy.noContributions}</p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full border-collapse text-left text-sm">
                    <thead>
                      <tr className="border-b border-line text-xs uppercase text-muted">
                        <th className="py-2 pr-4">{copy.contributionHeaders.courseUnit}</th>
                        <th className="py-2 pr-4">{copy.contributionHeaders.grade}</th>
                        <th className="py-2 pr-4">{copy.contributionHeaders.weight}</th>
                        <th className="py-2 pr-4">{copy.contributionHeaders.recency}</th>
                        <th className="py-2">{copy.contributionHeaders.share}</th>
                      </tr>
                    </thead>
                    <tbody>
                      {explanationQuery.data.contributions.map((c) => (
                        <tr key={c.courseUnit} className="border-b border-line/60">
                          <td className="py-2.5 pr-4 font-semibold text-fg">{c.courseUnit}</td>
                          <td className="py-2.5 pr-4 text-fg">{c.grade}</td>
                          <td className="py-2.5 pr-4 text-muted">{c.weight}</td>
                          <td className="py-2.5 pr-4 text-muted">{c.recencyFactor}</td>
                          <td className="py-2.5 font-semibold text-accent">{c.percentageOfLevel}%</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}
        </Card>
      )}
    </div>
  )
}
