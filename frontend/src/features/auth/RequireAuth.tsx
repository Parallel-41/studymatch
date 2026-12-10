import type { ReactNode } from 'react'
import { Link, Navigate, useLocation } from 'react-router'
import type { Role } from '../../api/session'
import { Button, PageHeader } from '../../components/ui'
import { messages } from '../../i18n/messages'
import { useAuth } from './useAuth'

type RequireAuthProps = {
  /** The roles that may open the page; without roles any signed-in user may. */
  roles?: readonly Role[]
  children: ReactNode
}

/** A protected page: signed out it goes to the sign-in page and comes back after; a wrong role sees "no access". */
export function RequireAuth({ roles, children }: RequireAuthProps) {
  const auth = useAuth()
  const location = useLocation()

  if (auth.status === 'signedOut') {
    return <Navigate to="/entrar" replace state={{ from: `${location.pathname}${location.search}` }} />
  }
  if (auth.status === 'checking') {
    return <p role="status" className="text-muted">{messages.auth.checking}</p>
  }
  if (auth.status === 'error') {
    return (
      <>
        <PageHeader title={messages.auth.checkFailed} subtitle={messages.auth.checkFailedText} />
        <Button onClick={auth.retry}>{messages.auth.retry}</Button>
      </>
    )
  }
  if (roles && !roles.includes(auth.user.role)) {
    return (
      <>
        <PageHeader title={messages.auth.forbidden} subtitle={messages.auth.forbiddenText} />
        <Link to="/" className="font-semibold text-accent">
          {messages.notFound.back}
        </Link>
      </>
    )
  }
  return children
}
