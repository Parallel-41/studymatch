import { type ChangeEvent, type FormEvent, useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '../../api/client'
import { Badge, Button, Card } from '../../components/ui'
import { messages } from '../../i18n/messages'
import { useAuth } from '../auth/useAuth'
import { AREA_ORDER, areaColor, areaLabel } from './areaMeta'

export function StudentSelfAssessment() {
  const auth = useAuth()
  const studentId = auth.status === 'signedIn' ? auth.user.studentId : null
  const queryClient = useQueryClient()
  const { studentArea } = messages
  const copy = studentArea.selfAssessment

  const [levels, setLevels] = useState<Record<string, number>>({})
  const [touched, setTouched] = useState<Record<string, boolean>>({})
  const [validationError, setValidationError] = useState<string | null>(null)
  const [savedNotice, setSavedNotice] = useState<string | null>(null)

  const assessmentQuery = useQuery({
    queryKey: ['student', studentId, 'self-assessment'],
    queryFn: () => api.getSelfAssessment(studentId!),
    enabled: studentId !== null,
  })

  useEffect(() => {
    if (assessmentQuery.data) {
      setLevels({ ...assessmentQuery.data.levels })
      setTouched({})
    }
  }, [assessmentQuery.data])

  const saveMutation = useMutation({
    mutationFn: (updatedLevels: Record<string, number>) =>
      api.saveSelfAssessment(studentId!, { levels: updatedLevels }),
    onSuccess: async () => {
      setTouched({})
      setValidationError(null)
      setSavedNotice(copy.savedSuccess)
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['student', studentId, 'self-assessment'] }),
        queryClient.invalidateQueries({ queryKey: ['student', studentId, 'profile'] }),
      ])
    },
    onError: (err: unknown) => {
      setSavedNotice(null)
      setValidationError(err instanceof Error ? err.message : copy.saveError)
    },
  })

  if (studentId === null) {
    return (
      <div className="rounded-xl border border-bad/40 bg-bad-soft p-4 text-sm text-bad" role="alert">
        {studentArea.noStudentLinked}
      </div>
    )
  }

  if (assessmentQuery.isLoading) {
    return (
      <p className="text-sm text-muted" role="status">
        {studentArea.loading}
      </p>
    )
  }

  if (assessmentQuery.isError) {
    return (
      <div className="rounded-xl border border-bad/40 bg-bad-soft p-4 text-sm text-bad" role="alert">
        {assessmentQuery.error instanceof Error ? assessmentQuery.error.message : studentArea.loadError}
      </div>
    )
  }

  const handleSliderChange = (code: string, value: number) => {
    setLevels((prev) => ({ ...prev, [code]: value }))
    setTouched((prev) => ({ ...prev, [code]: true }))
    setValidationError(null)
    setSavedNotice(null)
  }

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()

    const updatedLevels: Record<string, number> = {}
    for (const code of AREA_ORDER) {
      if (touched[code] && levels[code] !== undefined) {
        updatedLevels[code] = levels[code]
      }
    }

    if (Object.keys(updatedLevels).length === 0) {
      setValidationError(copy.emptyError)
      setSavedNotice(null)
      return
    }

    saveMutation.mutate(updatedLevels)
  }

  return (
    <Card title={copy.formTitle} description={copy.formDescription}>
      <form onSubmit={handleSubmit} className="flex flex-col gap-5">
        <div className="grid gap-4 md:grid-cols-2">
          {AREA_ORDER.map((code) => {
            const currentValue = levels[code]
            const hasValue = currentValue !== undefined
            const inputId = `student-self-assessment-${code}`

            return (
              <div key={code} className="rounded-lg border border-line bg-ink-850 p-4">
                <div className="mb-2 flex items-center justify-between gap-2">
                  <label htmlFor={inputId} className="flex items-center gap-2 text-sm font-semibold text-fg">
                    <Badge area={code}>{areaLabel(code)}</Badge>
                  </label>
                  <span className="text-sm font-bold text-fg">
                    {hasValue ? `${currentValue} / 100` : studentArea.notSetYet}
                  </span>
                </div>
                <input
                  id={inputId}
                  type="range"
                  min={0}
                  max={100}
                  value={currentValue ?? 50}
                  aria-label={areaLabel(code)}
                  style={{ accentColor: areaColor(code) }}
                  onChange={(event: ChangeEvent<HTMLInputElement>) =>
                    handleSliderChange(code, Number(event.target.value))
                  }
                  className="w-full cursor-pointer"
                />
              </div>
            )
          })}
        </div>

        {validationError && (
          <div className="rounded-lg border border-bad/40 bg-bad-soft p-3 text-sm text-bad" role="alert">
            {validationError}
          </div>
        )}

        {savedNotice && (
          <div className="rounded-lg border border-ok/40 bg-ok-soft p-3 text-sm text-ok" role="status">
            {savedNotice}
          </div>
        )}

        <div>
          <Button type="submit" disabled={saveMutation.isPending}>
            {saveMutation.isPending ? copy.savingButton : copy.saveButton}
          </Button>
        </div>
      </form>
    </Card>
  )
}
