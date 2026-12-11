import { type FormEvent, useId, useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../../api/client'
import { Button } from '../../components/ui'
import { messages } from '../../i18n/messages'

type PeerReviewFormProps = {
  studentId: number
  formationId: number
  mate: { studentId: number; name: string }
}

const SCORES = [1, 2, 3, 4, 5]

/** Rate one group mate from 1 to 5, with an optional comment (#178). */
export function PeerReviewForm({ studentId, formationId, mate }: PeerReviewFormProps) {
  const copy = messages.studentArea.groups.review
  const id = useId()
  const queryClient = useQueryClient()
  const [score, setScore] = useState(3)
  const [comment, setComment] = useState('')

  const send = useMutation({
    mutationFn: () => api.reviewPeer(studentId, { formationId, revieweeId: mate.studentId, score, comment }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['student', studentId, 'peer-reviews'] }),
  })

  const submit = (event: FormEvent) => {
    event.preventDefault()
    send.mutate()
  }

  return (
    <form onSubmit={submit} className="mt-2 flex flex-col gap-2">
      <fieldset className="m-0 flex flex-col gap-2 border-0 p-0">
        <legend className="sr-only">{`${copy.legend} ${mate.name}`}</legend>
        <div className="flex flex-wrap items-end gap-3">
          <div className="flex flex-col gap-1">
            <label htmlFor={`${id}-score`} className="text-xs font-semibold text-fg">
              {copy.score}
            </label>
            <select
              id={`${id}-score`}
              value={score}
              onChange={(event) => setScore(Number(event.target.value))}
              className="h-9 rounded-lg border border-line-strong bg-ink-850 px-2 text-fg"
            >
              {SCORES.map((value) => (
                <option key={value} value={value}>
                  {value}
                </option>
              ))}
            </select>
          </div>
          <Button type="submit" size="sm" disabled={send.isPending}>
            {send.isPending ? copy.sending : copy.submit}
          </Button>
        </div>
        <label htmlFor={`${id}-comment`} className="text-xs font-semibold text-fg">
          {copy.comment}
        </label>
        <textarea
          id={`${id}-comment`}
          value={comment}
          maxLength={500}
          rows={2}
          aria-describedby={`${id}-hint`}
          onChange={(event) => setComment(event.target.value)}
          className="rounded-lg border border-line-strong bg-ink-850 px-3 py-2 text-sm text-fg"
        />
        <p id={`${id}-hint`} className="m-0 text-xs text-faint">
          {copy.commentHint}
        </p>
      </fieldset>
      {send.isError && (
        <p className="m-0 text-xs text-bad" role="alert">
          {send.error instanceof Error ? send.error.message : copy.error}
        </p>
      )}
    </form>
  )
}
