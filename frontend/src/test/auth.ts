import { vi } from 'vitest'
import { api } from '../api/client'
import { saveSession, type Role, type SessionUser } from '../api/session'

/** One user per role, as the demo accounts of V13 (#172). */
export const TEST_USERS: Record<Role, SessionUser> = {
  ADMIN: { email: 'admin@upt.pt', name: 'Admin', role: 'ADMIN', studentId: null },
  TEACHER: { email: 'teacher1@upt.pt', name: 'Demo Teacher 1', role: 'TEACHER', studentId: null },
  STUDENT: { email: 'ana.ribeiro@upt.pt', name: 'Ana Ribeiro', role: 'STUDENT', studentId: 1 },
}

export const sessionOf = (user: SessionUser) => ({
  token: `token-${user.role.toLowerCase()}`,
  expiresAt: new Date(Date.now() + 60 * 60 * 1000).toISOString(),
  user,
})

/** Starts a test signed in: a stored session, and `GET /api/auth/me` answering with its user. */
export function signInAs(role: Role) {
  const user = TEST_USERS[role]
  vi.spyOn(api, 'me').mockResolvedValue(user)
  saveSession(sessionOf(user))
  return user
}
