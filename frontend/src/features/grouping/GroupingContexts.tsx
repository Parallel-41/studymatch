import { useEffect, useState } from 'react'
import { api } from '../../api/client'
import type { GroupingContext, GroupingContextDraft, GroupingEligibleStudent } from '../../api/types'
import { EmptyState, ErrorState, LoadingState } from '../../components/AsyncState'
import GroupingContextForm from './GroupingContextForm'
import GroupingConstraints from './GroupingConstraints'
import GroupingStudentPicker from './GroupingStudentPicker'
import GroupsPage from './GroupsPage'
import './grouping.css'

function GroupingContexts({ initialContextId }: { initialContextId?: number } = {}) {
  const [contexts, setContexts] = useState<GroupingContext[]>([])
  const [contextsLoaded, setContextsLoaded] = useState(false)
  const [contextError, setContextError] = useState<string | null>(null)
  const [students, setStudents] = useState<GroupingEligibleStudent[]>([])
  const [studentsLoaded, setStudentsLoaded] = useState(false)
  const [studentsError, setStudentsError] = useState<string | null>(null)
  const [selectedContextId, setSelectedContextId] = useState<number | null>(initialContextId ?? null)
  const [selectedContext, setSelectedContext] = useState<GroupingContext | null>(null)
  const [loadedContextId, setLoadedContextId] = useState<number | null>(null)
  const [detailError, setDetailError] = useState<{ contextId: number; message: string } | null>(null)
  const [selectedStudentIds, setSelectedStudentIds] = useState<number[]>([])
  const [isCreating, setIsCreating] = useState(false)
  const [savingParticipants, setSavingParticipants] = useState(false)
  const [participantsError, setParticipantsError] = useState<string | null>(null)
  const [contextsRetryKey, setContextsRetryKey] = useState(0)
  const [studentsRetryKey, setStudentsRetryKey] = useState(0)
  const [detailRetryKey, setDetailRetryKey] = useState(0)

  useEffect(() => {
    let active = true
    api.groupingContexts()
      .then((items) => {
        if (active) {
          setContexts(items)
          setSelectedContextId((current) => items.find((item) => item.id === current)?.id ?? items[0]?.id ?? null)
          setContextError(null)
        }
      })
      .catch((error: unknown) => {
        if (active) setContextError(error instanceof Error ? error.message : 'Unable to load contexts.')
      })
      .finally(() => {
        if (active) setContextsLoaded(true)
      })

    return () => {
      active = false
    }
  }, [contextsRetryKey])

  useEffect(() => {
    let active = true
    api.groupingStudents()
      .then((items) => {
        if (active) {
          setStudents(items)
          setStudentsError(null)
        }
      })
      .catch((error: unknown) => {
        if (active) setStudentsError(error instanceof Error ? error.message : 'Unable to load students.')
      })
      .finally(() => {
        if (active) setStudentsLoaded(true)
      })

    return () => {
      active = false
    }
  }, [studentsRetryKey])

  useEffect(() => {
    if (selectedContextId === null || loadedContextId === selectedContextId) return
    let active = true
    api.groupingContext(selectedContextId)
      .then((context) => {
        if (active && context) {
          setSelectedContext(context)
          setLoadedContextId(context.id)
          setSelectedStudentIds(context.studentIds)
          setDetailError(null)
        } else if (active) {
          setDetailError({ contextId: selectedContextId, message: 'This context is no longer available.' })
        }
      })
      .catch((error: unknown) => {
        if (active) {
          setDetailError({
            contextId: selectedContextId,
            message: error instanceof Error ? error.message : 'Unable to load this context.',
          })
        }
      })

    return () => {
      active = false
    }
  }, [selectedContextId, loadedContextId, detailRetryKey])

  useEffect(() => {
    if (initialContextId !== undefined) setSelectedContextId(initialContextId)
  }, [initialContextId])

  const createContext = async (draft: GroupingContextDraft) => {
    const created = await api.createGroupingContext(draft)
    setContexts((current) => [created, ...current.filter((context) => context.id !== created.id)])
    setSelectedContext(created)
    setLoadedContextId(created.id)
    setSelectedContextId(created.id)
    setSelectedStudentIds(created.studentIds)
    setIsCreating(false)
  }

  const saveParticipants = async () => {
    if (selectedContextId === null) return
    setSavingParticipants(true)
    setParticipantsError(null)
    try {
      const updated = await api.saveGroupingParticipants(selectedContextId, selectedStudentIds)
      setSelectedContext(updated)
      setLoadedContextId(updated.id)
      setContexts((current) => current.map((context) => context.id === updated.id ? updated : context))
    } catch (error) {
      setParticipantsError(error instanceof Error ? error.message : 'Unable to save participants.')
    } finally {
      setSavingParticipants(false)
    }
  }

  const currentContext = loadedContextId === selectedContextId ? selectedContext : null
  const currentDetailError = detailError?.contextId === selectedContextId ? detailError.message : null
  const contextLoading = !contextsLoaded && !contextError
  const studentsLoading = !studentsLoaded && !studentsError
  const detailLoading = selectedContextId !== null && !currentContext && !currentDetailError
  const participantsChanged = currentContext !== null
    && (selectedStudentIds.length !== currentContext.studentIds.length
      || selectedStudentIds.some((id) => !currentContext.studentIds.includes(id)))

  const contextParticipants = currentContext === null
    ? []
    : students
      .filter((student) => currentContext.studentIds.includes(student.id))
      .map((student) => ({ id: student.id, name: student.name, number: student.number }))

  return (
    <section className="grouping-contexts-page" aria-labelledby="grouping-contexts-title">
      <header className="grouping-contexts-heading">
        <div>
          <p className="section-kicker">Team formation</p>
          <h2 id="grouping-contexts-title">Grouping contexts</h2>
          <p>Define a group activity and choose its participants.</p>
        </div>
        {!isCreating ? (
          <button type="button" className="new-context-button" onClick={() => setIsCreating(true)}>
            New context
          </button>
        ) : null}
      </header>

      {isCreating ? (
        <div className="grouping-context-form-panel">
          <GroupingContextForm onSubmit={createContext} onCancel={() => setIsCreating(false)} />
        </div>
      ) : null}

      <div className="grouping-contexts-layout">
        <aside className="grouping-context-list" aria-labelledby="context-list-title">
          <div className="context-list-heading">
            <h3 id="context-list-title">Contexts</h3>
            <span>{contexts.length}</span>
          </div>
          {contextLoading ? <LoadingState message="Loading contexts..." /> : null}
          {contextError ? (
            <ErrorState error={contextError} onRetry={() => {
              setContextsLoaded(false)
              setContextError(null)
              setContextsRetryKey((key) => key + 1)
            }} />
          ) : null}
          {!contextLoading && !contextError && contexts.length === 0 ? (
            <EmptyState className="context-list-empty" message="No contexts yet." />
          ) : null}
          <ul>
            {contexts.map((context) => (
              <li key={context.id}>
                <button
                  type="button"
                  className="grouping-context-list-item"
                  aria-pressed={selectedContextId === context.id}
                  onClick={() => {
                    setSelectedContextId(context.id)
                    setDetailError(null)
                    setParticipantsError(null)
                  }}
                >
                  <strong>{context.name}</strong>
                  <span>{context.studentIds.length} participants</span>
                </button>
              </li>
            ))}
          </ul>
        </aside>

        <div className="grouping-context-detail">
          {detailLoading ? <LoadingState message="Loading context..." /> : null}
          {currentDetailError ? (
            <ErrorState error={currentDetailError} onRetry={() => {
              setDetailError(null)
              setDetailRetryKey((key) => key + 1)
            }} />
          ) : null}
          {!contextLoading && !contextError && !contexts.length && !isCreating ? (
            <EmptyState className="context-detail-empty" message="Create a context to choose its participants." />
          ) : null}
          {currentContext ? (
            <>
              <header className="selected-context-heading">
                <div>
                  <p className="section-kicker">Selected context</p>
                  <h3>{currentContext.name}</h3>
                  <p>{currentContext.description || 'No description provided.'}</p>
                </div>
                <span className="context-date">
                  Created {new Intl.DateTimeFormat('en', { dateStyle: 'medium' }).format(new Date(currentContext.createdAt))}
                </span>
              </header>

              {studentsLoading ? <LoadingState message="Loading student profiles..." /> : null}
              {studentsError ? (
                <ErrorState error={studentsError} onRetry={() => {
                  setStudentsLoaded(false)
                  setStudentsError(null)
                  setStudentsRetryKey((key) => key + 1)
                }} />
              ) : null}
              {studentsLoaded && !studentsError ? (
                <>
                  <GroupingStudentPicker
                    students={students}
                    selectedStudentIds={selectedStudentIds}
                    onChange={setSelectedStudentIds}
                  />
                  {participantsError ? (
                    <ErrorState error={participantsError} onRetry={() => void saveParticipants()} />
                  ) : null}
                  <div className="participant-save-row">
                    <p>{selectedStudentIds.length} participants selected</p>
                    <button
                      type="button"
                      className="save-participants-button"
                      disabled={savingParticipants || !participantsChanged}
                      onClick={() => void saveParticipants()}
                    >
                      {savingParticipants ? 'Saving...' : 'Save participants'}
                    </button>
                  </div>
                </>
              ) : null}

              {studentsLoaded && !studentsError ? (
                <GroupingConstraints
                  contextId={currentContext.id}
                  participants={contextParticipants}
                />
              ) : null}

              <GroupsPage key={currentContext.id} contextId={currentContext.id} />
            </>
          ) : null}
        </div>

      </div>
    </section>
  )
}

export default GroupingContexts
