import { type FormEvent, useCallback, useEffect, useState } from 'react'
import { api } from '../../api/client'
import type {
  AssessmentSeason,
  CourseUnit,
  TrajectoryResponse,
} from '../../api/types'
import { Button, Card, Stat } from '../../components/ui'
import { useAuth } from '../auth/useAuth'
import { currentAcademicYear } from './academicYear'
import { SEASONS } from './studentOptions'

type TrajectoryViewProps = {
  studentId?: number
}

const academicYearPattern = /^\d{4}\/\d{2}$/

function TrajectoryView({ studentId }: TrajectoryViewProps) {
  const auth = useAuth()
  const signedInUser = auth.status === 'signedIn' ? auth.user : undefined
  const isAdmin = signedInUser?.role === 'ADMIN'

  const defaultStudentId =
    studentId !== undefined
      ? String(studentId)
      : signedInUser?.studentId != null
        ? String(signedInUser.studentId)
        : ''

  const [adminStudentIdInput, setAdminStudentIdInput] = useState<string | null>(null)
  const effectiveStudentIdStr =
    studentId !== undefined
      ? String(studentId)
      : isAdmin && adminStudentIdInput !== null
        ? adminStudentIdInput
        : defaultStudentId

  const activeStudentId = Number(effectiveStudentIdStr)
  const hasValidStudentId = Number.isInteger(activeStudentId) && activeStudentId > 0

  const [trajectory, setTrajectory] = useState<TrajectoryResponse | null>(null)
  const [units, setUnits] = useState<CourseUnit[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  const [courseUnitCode, setCourseUnitCode] = useState('')
  const [academicYear, setAcademicYear] = useState(currentAcademicYear().slice(0, 7))
  const [savingEnrolment, setSavingEnrolment] = useState(false)

  const [attemptEnrolmentId, setAttemptEnrolmentId] = useState<number | null>(null)
  const [season, setSeason] = useState<AssessmentSeason>('NORMAL')
  const [grade, setGrade] = useState('')
  const [attemptDate, setAttemptDate] = useState('')
  const [savingAttempt, setSavingAttempt] = useState(false)

  const loadTrajectory = useCallback(async (id: number) => {
    setLoading(true)
    setError(null)
    try {
      const data = await api.studentTrajectory(id)
      setTrajectory(data)
    } catch (err) {
      setTrajectory(null)
      setError(err instanceof Error ? err.message : 'Unable to load academic trajectory.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    if (!hasValidStudentId) return
    let active = true
    Promise.resolve().then(() => {
      if (!active) return
      setLoading(true)
      setError(null)
      return api.studentTrajectory(activeStudentId)
    }).then((data) => {
      if (!active || !data) return
      setTrajectory(data)
    }).catch((err) => {
      if (!active) return
      setTrajectory(null)
      setError(err instanceof Error ? err.message : 'Unable to load academic trajectory.')
    }).finally(() => {
      if (active) setLoading(false)
    })
    return () => {
      active = false
    }
  }, [activeStudentId, hasValidStudentId])

  useEffect(() => {
    let active = true
    api.courseUnits()
      .then((list) => {
        if (!active) return
        setUnits(list)
        setCourseUnitCode((prev) => prev || list[0]?.code || '')
      })
      .catch(() => {
        // Course unit options are optional when viewing trajectory only
      })
    return () => {
      active = false
    }
  }, [])

  const handleEnrolmentSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setNotice(null)
    if (!hasValidStudentId) {
      setError('A valid student ID is required.')
      return
    }
    const trimmedYear = academicYear.trim()
    if (!courseUnitCode.trim() || !academicYearPattern.test(trimmedYear)) {
      setError('Select a course unit and an academic year formatted as YYYY/YY.')
      return
    }

    setSavingEnrolment(true)
    setError(null)
    try {
      await api.createEnrolment(activeStudentId, {
        courseUnitCode: courseUnitCode.trim(),
        academicYear: trimmedYear,
      })
      setNotice('Enrolment saved.')
      await loadTrajectory(activeStudentId)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to create enrolment.')
    } finally {
      setSavingEnrolment(false)
    }
  }

  const handleWithdraw = async (enrolmentId: number) => {
    if (!hasValidStudentId) return
    setSavingEnrolment(true)
    setError(null)
    setNotice(null)
    try {
      await api.withdrawEnrolment(enrolmentId)
      setNotice('Enrolment withdrawn.')
      await loadTrajectory(activeStudentId)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to withdraw enrolment.')
    } finally {
      setSavingEnrolment(false)
    }
  }

  const handleAttemptSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!hasValidStudentId || attemptEnrolmentId === null) return
    setNotice(null)

    const parsedGrade = grade.trim() === '' ? null : Number(grade)
    if (
      parsedGrade !== null &&
      (!Number.isInteger(parsedGrade) || parsedGrade < 0 || parsedGrade > 20)
    ) {
      setError('Grade must be an integer between 0 and 20.')
      return
    }

    setSavingAttempt(true)
    setError(null)
    try {
      await api.addEnrolmentAttempt(attemptEnrolmentId, {
        season,
        grade: parsedGrade,
        date: attemptDate.trim() === '' ? null : attemptDate.trim(),
      })
      setGrade('')
      setAttemptDate('')
      setAttemptEnrolmentId(null)
      setNotice('Attempt recorded.')
      await loadTrajectory(activeStudentId)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to add attempt.')
    } finally {
      setSavingAttempt(false)
    }
  }

  const visibleTrajectory = hasValidStudentId ? trajectory : null
  const hasYears = Boolean(visibleTrajectory && visibleTrajectory.years.length > 0)

  return (
    <section aria-label="Academic trajectory" className="flex flex-col gap-6">
      {isAdmin && studentId === undefined ? (
        <Card>
          <label className="flex flex-col gap-1 text-sm font-medium">
            <span>Student ID</span>
            <input
              aria-label="Student ID"
              type="number"
              min={1}
              value={effectiveStudentIdStr}
              onChange={(event) => setAdminStudentIdInput(event.target.value)}
            />
          </label>
        </Card>
      ) : null}

      {loading ? <p role="status">Loading trajectory...</p> : null}
      {error ? <div role="alert">{error}</div> : null}
      {notice ? <p role="status">{notice}</p> : null}

      {!loading && !error && !hasValidStudentId ? (
        <p>No student selected for trajectory lookup.</p>
      ) : null}

      {!loading && visibleTrajectory ? (
        <>
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            <Stat label="Completed ECTS" value={String(visibleTrajectory.summary.completedEcts)} />
            <Stat
              label="Weighted average"
              value={
                visibleTrajectory.summary.weightedAverage !== null
                  ? visibleTrajectory.summary.weightedAverage.toFixed(2)
                  : '—'
              }
            />
            <Stat label="Passed units" value={String(visibleTrajectory.summary.passedUnits)} />
            <Stat label="In-progress units" value={String(visibleTrajectory.summary.inProgressUnits)} />
          </div>

          {!hasYears ? (
            <p>No academic enrolments recorded.</p>
          ) : (
            <div className="flex flex-col gap-4">
              {visibleTrajectory.years.map((year) => (
                <Card key={year.academicYear}>
                  <h3>Academic year {year.academicYear}</h3>
                  {year.semesters.map((semester) => (
                    <div key={`${year.academicYear}-${semester.semester}`} className="mt-4">
                      <h4>Semester {semester.semester}</h4>
                      <div className="table-wrap">
                        <table>
                          <thead>
                            <tr>
                              <th>Course unit</th>
                              <th>ECTS</th>
                              <th>Status</th>
                              <th>Final grade</th>
                              <th>Attempts</th>
                              <th>Actions</th>
                            </tr>
                          </thead>
                          <tbody>
                            {semester.enrolments.map((enrolment) => (
                              <tr key={enrolment.id}>
                                <td>
                                  {enrolment.courseUnitCode} — {enrolment.courseUnitName}
                                </td>
                                <td>{enrolment.ects}</td>
                                <td>{enrolment.status}</td>
                                <td>{enrolment.finalGrade ?? '—'}</td>
                                <td>
                                  {enrolment.attempts.length === 0
                                    ? 'No attempts'
                                    : enrolment.attempts
                                        .map(
                                          (att) =>
                                            `${att.season}: ${att.grade ?? '—'}${att.date ? ` (${att.date})` : ''}`,
                                        )
                                        .join(', ')}
                                </td>
                                <td>
                                  <Button
                                    size="sm"
                                    variant="ghost"
                                    onClick={() => setAttemptEnrolmentId(enrolment.id)}
                                  >
                                    Add attempt
                                  </Button>
                                  {enrolment.status !== 'WITHDRAWN' ? (
                                    <Button
                                      size="sm"
                                      variant="ghost"
                                      disabled={savingEnrolment}
                                      onClick={() => void handleWithdraw(enrolment.id)}
                                    >
                                      Withdraw
                                    </Button>
                                  ) : null}
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    </div>
                  ))}
                </Card>
              ))}
            </div>
          )}

          {attemptEnrolmentId !== null ? (
            <Card>
              <form onSubmit={handleAttemptSubmit} noValidate>
                <h4>Add attempt to enrolment #{attemptEnrolmentId}</h4>
                <label>
                  <span>Season</span>
                  <select
                    aria-label="Attempt season"
                    value={season}
                    onChange={(event) => setSeason(event.target.value as AssessmentSeason)}
                  >
                    {SEASONS.map((opt) => (
                      <option key={opt.value} value={opt.value}>
                        {opt.label}
                      </option>
                    ))}
                  </select>
                </label>
                <label>
                  <span>Grade (0-20)</span>
                  <input
                    aria-label="Attempt grade"
                    type="number"
                    min={0}
                    max={20}
                    value={grade}
                    onChange={(event) => setGrade(event.target.value)}
                  />
                </label>
                <label>
                  <span>Date</span>
                  <input
                    aria-label="Attempt date"
                    type="date"
                    value={attemptDate}
                    onChange={(event) => setAttemptDate(event.target.value)}
                  />
                </label>
                <Button type="submit" disabled={savingAttempt}>
                  {savingAttempt ? 'Saving...' : 'Save attempt'}
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  onClick={() => setAttemptEnrolmentId(null)}
                >
                  Cancel
                </Button>
              </form>
            </Card>
          ) : null}

          <Card>
            <form onSubmit={handleEnrolmentSubmit} noValidate>
              <h4>Enroll in course unit</h4>
              <label>
                <span>Course unit</span>
                <select
                  aria-label="Enrolment course unit"
                  value={courseUnitCode}
                  onChange={(event) => setCourseUnitCode(event.target.value)}
                >
                  {units.map((unit) => (
                    <option key={unit.code} value={unit.code}>
                      {unit.code} — {unit.name}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                <span>Academic year (YYYY/YY)</span>
                <input
                  aria-label="Enrolment academic year"
                  value={academicYear}
                  placeholder="2026/27"
                  onChange={(event) => setAcademicYear(event.target.value)}
                />
              </label>
              <Button type="submit" disabled={savingEnrolment}>
                {savingEnrolment ? 'Enrolling...' : 'Enroll'}
              </Button>
            </form>
          </Card>
        </>
      ) : null}
    </section>
  )
}

export default TrajectoryView