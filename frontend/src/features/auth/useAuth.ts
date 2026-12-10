import { useCallback, useSyncExternalStore } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '../../api/client'
import { clearSession, getSession, saveSession, subscribeSession, type SessionUser } from '../../api/session'

export type AuthState =
  | { status: 'signedOut' }
  | { status: 'checking' }
  | { status: 'error'; retry: () => void }
  | { status: 'signedIn'; user: SessionUser }

const meKey = (token: string | undefined) => ['auth', 'me', token] as const

/**
 * Who is signed in. The user comes from `GET /api/auth/me` (#180 PR 2); right after sign-in the user of the
 * login response fills that query, so the first page does not wait for a second request.
 */
export function useAuth() {
  const session = useSyncExternalStore(subscribeSession, getSession)
  const queryClient = useQueryClient()
  const me = useQuery({
    queryKey: meKey(session?.token),
    queryFn: api.me,
    enabled: session !== null,
    retry: false,
    staleTime: Infinity,
  })

  const signIn = useCallback(
    async (email: string, password: string) => {
      const newSession = await api.login(email, password)
      queryClient.setQueryData(meKey(newSession.token), newSession.user)
      saveSession(newSession)
      return newSession.user
    },
    [queryClient],
  )

  const signOut = useCallback(async () => {
    await api.logout()
    clearSession()
    queryClient.clear()
  }, [queryClient])

  let state: AuthState
  if (session === null) state = { status: 'signedOut' }
  else if (me.data) state = { status: 'signedIn', user: me.data }
  else if (me.isError) state = { status: 'error', retry: () => void me.refetch() }
  else state = { status: 'checking' }

  return { ...state, signIn, signOut }
}
