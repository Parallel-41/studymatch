import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { ApiError, api } from '../../api/client'
import type { GroupFormation } from '../../api/types'
import { Button } from '../../components/ui/Button'
import { PageHeader } from '../../components/ui/PageHeader'
import { messages } from '../../i18n/messages'

const copy = messages.grouping.formationBoard

export function FormationBoardPage() {
  const { contextId: contextParam, formationId: formationParam } = useParams()
  const contextId = Number(contextParam)
  const formationId = Number(formationParam)
  const key = `${contextId}:${formationId}`
  const [formation, setFormation] = useState<GroupFormation | null>(null)
  const [loadedKey, setLoadedKey] = useState('')
  const [loadError, setLoadError] = useState<{ key: string; message: string } | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)
  const [studentId, setStudentId] = useState('')
  const [destination, setDestination] = useState('')
  const [moving, setMoving] = useState(false)
  const [accepting, setAccepting] = useState(false)
  const [markingReady, setMarkingReady] = useState(false)
  const [needsReady, setNeedsReady] = useState(false)

  useEffect(() => {
    let active = true
    api.groupFormation(contextId, formationId)
      .then((result) => {
        if (active) {
          setFormation(result)
          setLoadedKey(key)
          setLoadError(null)
        }
      })
      .catch((error: unknown) => {
        if (active) setLoadError({
          key,
          message: error instanceof Error ? error.message : copy.loadError,
        })
      })
    return () => { active = false }
  }, [contextId, formationId, key])

  const currentFormation = loadedKey === key ? formation : null
  const currentLoadError = loadError?.key === key ? loadError.message : null
  const loading = currentFormation === null && currentLoadError === null
  const members = currentFormation?.groups.flatMap((group) =>
    group.members.map((member) => ({ ...member, groupNumber: group.number })),
  ) ?? []
  const formationAccepted = currentFormation?.acceptedAt !== null

  const handleMove = async () => {
    if (!studentId || !destination) return
    setMoving(true)
    setActionError(null)
    setSuccess(null)
    try {
      const updated = await api.moveFormationStudent(
        contextId,
        formationId,
        Number(studentId),
        Number(destination),
      )
      setFormation(updated)
      setStudentId('')
      setDestination('')
    } catch (error) {
      setActionError(error instanceof Error ? error.message : copy.actionError)
    } finally {
      setMoving(false)
    }
  }

  const handleAccept = async () => {
    setAccepting(true)
    setNeedsReady(false)
    setActionError(null)
    setSuccess(null)
    try {
      setFormation(await api.acceptFormation(contextId, formationId))
    } catch (error) {
      setActionError(error instanceof Error ? error.message : copy.actionError)
      setNeedsReady(error instanceof ApiError && error.status === 409)
    } finally {
      setAccepting(false)
    }
  }

  const handleMarkReady = async () => {
    setMarkingReady(true)
    setActionError(null)
    setSuccess(null)
    try {
      await api.markGroupingContextReady(contextId)
      setNeedsReady(false)
      setSuccess(copy.ready)
    } catch (error) {
      setActionError(error instanceof Error ? error.message : copy.actionError)
    } finally {
      setMarkingReady(false)
    }
  }

  return (
    <>
      <PageHeader kicker={copy.kicker} title={copy.title} subtitle={copy.subtitle} />
      {loading ? <p role="status">{copy.loading}</p> : null}
      {currentLoadError ? <p role="alert">{currentLoadError}</p> : null}
      {currentFormation ? (
        <>
          <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
            <p className="m-0">{copy.totalScore}: <strong>{currentFormation.score.toFixed(1)} / 100</strong></p>
            <Link to={`/contextos/${contextId}`} className="font-semibold text-accent">{copy.back}</Link>
          </div>
          <section aria-label={copy.moveTitle} className="mb-6 flex flex-wrap items-end gap-3">
            <label className="grid gap-1 text-sm">
              {copy.student}
              <select disabled={formationAccepted} value={studentId} onChange={(event) => setStudentId(event.target.value)}>
                <option value="">{copy.selectStudent}</option>
                {members.map((member) => (
                  <option key={member.studentId} value={member.studentId}>
                    {member.name} ({copy.group} {member.groupNumber})
                  </option>
                ))}
              </select>
            </label>
            <label className="grid gap-1 text-sm">
              {copy.destination}
              <select disabled={formationAccepted} value={destination} onChange={(event) => setDestination(event.target.value)}>
                <option value="">{copy.selectDestination}</option>
                {currentFormation.groups.map((group) => (
                  <option key={group.number} value={group.number}>{copy.group} {group.number}</option>
                ))}
              </select>
            </label>
            <Button disabled={formationAccepted || !studentId || !destination || moving} onClick={() => void handleMove()}>
              {moving ? copy.moving : copy.move}
            </Button>
          </section>
          <div
            className="grid gap-4 overflow-x-auto pb-2"
            style={{ gridTemplateColumns: `repeat(${currentFormation.groups.length}, minmax(17rem, 1fr))` }}
          >
            {currentFormation.groups.map((group) => (
              <article key={group.number} className="min-w-0 rounded-xl border border-line bg-ink-900 p-4">
                <header className="mb-3 flex items-start justify-between gap-3">
                  <h2 className="m-0 text-lg font-bold">{copy.group} {group.number}</h2>
                  <span>{copy.score}: <strong>{group.score.toFixed(1)}</strong></span>
                </header>
                <p className="mb-4 text-sm text-muted">{group.explanation}</p>
                <h3 className="mb-2 text-sm font-semibold">{copy.members}</h3>
                {group.members.length ? (
                  <ul className="m-0 list-none space-y-3 p-0">
                    {group.members.map((member) => (
                      <li key={member.studentId} className="border-t border-line pt-2">
                        <strong className="block">{member.name}</strong>
                        <span className="text-sm text-muted">{member.number}</span>
                      </li>
                    ))}
                  </ul>
                ) : <p className="text-sm text-muted">{copy.emptyGroup}</p>}
              </article>
            ))}
          </div>
          {actionError ? <p role="alert" className="mt-4 text-bad">{actionError}</p> : null}
          {success ? <p role="status" className="mt-4">{success}</p> : null}
          <div className="mt-5 flex flex-wrap gap-3">
            {currentFormation.acceptedAt === null ? (
              <Button disabled={accepting || markingReady} onClick={() => void handleAccept()}>
                {accepting ? copy.accepting : copy.accept}
              </Button>
            ) : <p role="status">{copy.accepted}</p>}
            {needsReady ? (
              <Button variant="secondary" disabled={markingReady || accepting} onClick={() => void handleMarkReady()}>
                {markingReady ? copy.markingReady : copy.markReady}
              </Button>
            ) : null}
          </div>
        </>
      ) : null}
    </>
  )
}
