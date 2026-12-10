import { useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation } from 'react-router'
import { LogIn } from 'lucide-react'
import { ApiError } from '../../api/client'
import { homeFor } from '../../app/navigation'
import { Button, Card, Logo, PageHeader, TextField } from '../../components/ui'
import { messages } from '../../i18n/messages'
import { useAuth } from './useAuth'

const { auth: text } = messages

/** The API gives the same 401 for an unknown e-mail and a wrong password (ADR-0005), and 429 while locked. */
function signInError(error: unknown) {
  if (error instanceof ApiError && error.status === 401) return text.wrongCredentials
  if (error instanceof ApiError && error.status === 429) return text.locked
  return text.unreachable
}

/** Sign-in (#180 PR 2). After it the user goes back to the page that asked for it, or to their role's first page. */
export function LoginPage() {
  const auth = useAuth()
  const location = useLocation()
  const from = (location.state as { from?: string } | null)?.from
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  if (auth.status === 'signedIn') {
    return <Navigate to={from ?? homeFor(auth.user.role)} replace />
  }

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setSubmitting(true)
    setError(null)
    try {
      await auth.signIn(email.trim(), password)
    } catch (signInFailure) {
      setError(signInError(signInFailure))
      setSubmitting(false)
    }
  }

  return (
    <main id="conteudo" className="grid min-h-dvh place-items-center bg-ink-950 px-4 py-10 font-sans text-fg">
      <div className="w-full max-w-sm">
        <div className="mb-8 flex justify-center">
          <Logo />
        </div>
        <PageHeader title={text.title} subtitle={text.subtitle} />
        <Card>
          <form className="flex flex-col gap-4" onSubmit={submit}>
            <TextField
              label={text.email}
              type="email"
              autoComplete="username"
              required
              value={email}
              onChange={(event) => setEmail(event.target.value)}
            />
            <TextField
              label={text.password}
              type="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(event) => setPassword(event.target.value)}
            />
            {error && (
              <p role="alert" className="m-0 text-sm text-bad">
                {error}
              </p>
            )}
            <Button type="submit" icon={LogIn} disabled={submitting}>
              {submitting ? text.submitting : text.submit}
            </Button>
          </form>
        </Card>
        <p className="mt-6 text-center text-sm">
          <Link to="/" className="font-semibold text-accent">
            {messages.notFound.back}
          </Link>
        </p>
      </div>
    </main>
  )
}
