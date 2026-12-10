/** The roles of ADR-0005; what each may do comes with #173. */
export type Role = 'ADMIN' | 'TEACHER' | 'STUDENT'

/** `GET /api/auth/me` (UserResponse). `studentId` is null for admins and teachers. */
export type SessionUser = {
  email: string
  name: string
  role: Role
  studentId: number | null
}

/** `POST /api/auth/login` (LoginResponse): send `token` as `Authorization: Bearer <token>` until `expiresAt`. */
export type Session = {
  token: string
  expiresAt: string
  user: SessionUser
}

const STORAGE_KEY = 'studymatch.session'
const listeners = new Set<() => void>()
let current: Session | null | undefined

const isExpired = (session: Session) => !(Date.parse(session.expiresAt) > Date.now())

function readStored(): Session | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? (JSON.parse(raw) as Session) : null
  } catch {
    return null
  }
}

function store(session: Session | null) {
  try {
    if (session) localStorage.setItem(STORAGE_KEY, JSON.stringify(session))
    else localStorage.removeItem(STORAGE_KEY)
  } catch {
    // Storage can be unavailable (private mode); the session then lasts until the page is reloaded.
  }
}

/**
 * The session token, kept in localStorage so it survives a reload (ADR-0005 records that JavaScript can read it;
 * it expires after 8 h). An expired session counts as no session.
 */
export function getSession(): Session | null {
  if (current === undefined) current = readStored()
  if (current && isExpired(current)) current = null
  return current
}

export function saveSession(session: Session) {
  current = session
  store(session)
  listeners.forEach((listener) => listener())
}

export function clearSession() {
  const hadSession = current !== null
  current = null
  store(null)
  if (hadSession) listeners.forEach((listener) => listener())
}

export function subscribeSession(listener: () => void) {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

/**
 * `fetch` with the session token. A 401 on a request that carried a token means the session ended on the server
 * (expired or signed out elsewhere), so it is cleared and the protected pages send the user to the sign-in page.
 */
export async function apiFetch(input: string, init?: RequestInit): Promise<Response> {
  const session = getSession()
  if (!session) return init === undefined ? fetch(input) : fetch(input, init)

  const headers = new Headers(init?.headers)
  headers.set('Authorization', `Bearer ${session.token}`)
  const response = await fetch(input, { ...init, headers })
  if (response.status === 401) clearSession()
  return response
}
