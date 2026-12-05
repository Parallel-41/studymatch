import { type ChangeEvent, type FormEvent, useEffect, useState } from 'react'
import { api } from '../../api/client'
import type { StudentProfileData } from '../../api/types'
import { ErrorState, LoadingState } from '../../components/AsyncState'

type Props = {
  studentId: number
  onSaved?: (profile: StudentProfileData) => void
}

const AREAS = [
  { code: 'PROG', label: 'Programming' },
  { code: 'DB', label: 'Databases' },
  { code: 'WEB', label: 'Web Development' },
  { code: 'QUAL', label: 'Software Quality' },
  { code: 'MATH', label: 'Mathematics & Logic' },
  { code: 'SOFT', label: 'Soft Skills & Teamwork' },
] as const

export function SelfAssessmentForm({ studentId, onSaved }: Props) {
  const [levels, setLevels] = useState<Record<string, number>>({})
  const [touched, setTouched] = useState<Record<string, boolean>>({})
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [loadError, setLoadError] = useState<unknown>(null)
  const [formError, setFormError] = useState<string | null>(null)
  const [retryKey, setRetryKey] = useState(0)
  const [savedMessage, setSavedMessage] = useState<string | null>(null)

  useEffect(() => {
    let isCurrent = true

    void api.getSelfAssessment(studentId)
      .then((data) => {
        if (isCurrent) {
          setLevels({ ...data.levels })
        }
      })
      .catch((loadError: unknown) => {
        if (isCurrent) {
          setLoadError(loadError)
        }
      })
      .finally(() => {
        if (isCurrent) {
          setLoading(false)
        }
      })

    return () => {
      isCurrent = false
    }
  }, [studentId, retryKey])

  const handleSliderChange = (code: string, value: number) => {
    setLevels((prev) => ({ ...prev, [code]: value }))
    setTouched((prev) => ({ ...prev, [code]: true }))
    setFormError(null)
    setSavedMessage(null)
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()

    const updatedLevels: Record<string, number> = {}
    for (const area of AREAS) {
      if (touched[area.code] && levels[area.code] !== undefined) {
        updatedLevels[area.code] = levels[area.code]
      }
    }

    if (Object.keys(updatedLevels).length === 0) {
      setFormError('Adjust at least one area before saving.')
      return
    }

    setSaving(true)
    setFormError(null)
    setSavedMessage(null)

    try {
      await api.saveSelfAssessment(studentId, { levels: updatedLevels })
      const updatedProfile = await api.studentProfile(studentId)
      setTouched({})
      setSavedMessage('Self-assessment saved.')
      if (onSaved) {
        onSaved(updatedProfile)
      }
    } catch (saveError: unknown) {
      setFormError(saveError instanceof Error ? saveError.message : 'Unable to save self-assessment.')
    } finally {
      setSaving(false)
    }
  }

  if (loading) {
    return <LoadingState message="Loading self-assessment..." />
  }

  if (loadError) {
    return (
      <section className="student-form-panel" aria-label="Self-assessment">
        <h3>Self-assessment</h3>
        <ErrorState error={loadError} onRetry={() => {
          setLoading(true)
          setLoadError(null)
          setTouched({})
          setSavedMessage(null)
          setRetryKey((key) => key + 1)
        }} />
      </section>
    )
  }

  return (
    <section className="student-form-panel" aria-label="Self-assessment">
      <h3>Self-assessment</h3>
      <p className="profile-identity">
        Rate your confidence level (0–100) for the areas you want to assess. Unchanged areas remain unset.
      </p>

      <form onSubmit={handleSubmit}>
        <div className="student-form-grid">
          {AREAS.map((area) => {
            const currentValue = levels[area.code]
            const hasValue = currentValue !== undefined

            return (
              <label key={area.code} htmlFor={`self-assessment-${area.code}`}>
                <span>
                  <strong>{area.label}</strong>{' '}
                  {hasValue ? (
                    <span>({currentValue})</span>
                  ) : (
                    <span className="no-data-value">(No data yet)</span>
                  )}
                </span>
                <input
                  id={`self-assessment-${area.code}`}
                  type="range"
                  min={0}
                  max={100}
                  value={currentValue ?? 50}
                  onChange={(event: ChangeEvent<HTMLInputElement>) =>
                    handleSliderChange(area.code, Number(event.target.value))
                  }
                />
              </label>
            )
          })}
        </div>

        {formError ? (
          <div className="error-box" role="alert" style={{ marginTop: '14px' }}>
            {formError}
          </div>
        ) : null}

        {savedMessage ? (
          <p className="best-grade" role="status" style={{ marginTop: '14px' }}>
            {savedMessage}
          </p>
        ) : null}

        <div className="student-form-actions">
          <button type="submit" disabled={saving}>
            {saving ? 'Saving...' : 'Save self-assessment'}
          </button>
        </div>
      </form>
    </section>
  )
}
