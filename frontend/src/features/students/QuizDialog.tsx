import { useEffect, useState } from 'react'
import { api } from '../../api/client'
import type { Quiz, QuizAttemptResult } from '../../api/types'

type Props = { studentId: number; open?: boolean; onClose?: () => void }

export default function QuizDialog({ studentId, open: controlledOpen, onClose }: Props) {
  const [quizzes, setQuizzes] = useState<Quiz[]>([])
  const [open, setOpen] = useState(false)
  const [quiz, setQuiz] = useState<Quiz | null>(null)
  const [answers, setAnswers] = useState<Record<number, number>>({})
  const [result, setResult] = useState<QuizAttemptResult | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => { void api.quizzes().then(setQuizzes).catch(() => setError('Unable to load quizzes.')) }, [])

  useEffect(() => {
    setOpen(controlledOpen ?? false)
  }, [controlledOpen])

  useEffect(() => {
    if (controlledOpen && quizzes.length > 0 && !quiz) {
      setQuiz(quizzes[0])
      setAnswers({})
      setResult(null)
    }
  }, [controlledOpen, quizzes, quiz])

  const start = (selected: Quiz) => {
    setQuiz(selected)
    setAnswers({})
    setResult(null)
    setOpen(true)
  }

  const submit = async () => {
    if (!quiz) return
    try {
      setResult(await api.attemptQuiz(studentId, quiz.id, answers))
      setError(null)
    } catch (submissionError) {
      setError(submissionError instanceof Error ? submissionError.message : 'Unable to submit quiz.')
    }
  }

  return (
    <section className="quiz-section" aria-label="Competency quizzes">
      <h3>Competency quizzes</h3>
      {error ? <p className="error-box" role="alert">{error}</p> : null}
      <div className="quiz-actions">
        {quizzes.map((item) => <button type="button" key={item.id} onClick={() => start(item)}>Start {item.title}</button>)}
      </div>
      {open && quiz ? (
        <dialog open aria-label={quiz.title}>
          <h4>{quiz.title}</h4>
          {quiz.questions.map((question) => (
            <fieldset key={question.id}>
              <legend>{question.prompt}</legend>
              {question.options.map((option) => (
                <label key={option.id}>
                  <input type="radio" name={`question-${question.id}`} checked={answers[question.id] === option.id}
                    onChange={() => setAnswers((current) => ({ ...current, [question.id]: option.id }))} />
                  {option.text}
                </label>
              ))}
            </fieldset>
          ))}
          {result ? <p role="status">Score: {result.score}% ({result.correctAnswers}/{result.totalQuestions})</p> : null}
          <button type="button" onClick={() => void submit()} disabled={Object.keys(answers).length !== quiz.questions.length}>Submit quiz</button>
          <button type="button" onClick={() => { setOpen(false); onClose?.() }}>Close</button>
        </dialog>
      ) : null}
    </section>
  )
}
