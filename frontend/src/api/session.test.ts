import { afterEach, describe, expect, it, vi } from 'vitest'
import { api } from './client'
import { apiFetch, clearSession, getSession, saveSession } from './session'
import { TEST_USERS, sessionOf } from '../test/auth'

const jsonResponse = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

describe('session token (ADR-0005, #180 PR 2)', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('sends no Authorization header and the same arguments as before when signed out', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(200, []))
    vi.stubGlobal('fetch', fetchMock)

    await apiFetch('/api/students')

    expect(fetchMock).toHaveBeenCalledWith('/api/students')
  })

  it('sends the token as a Bearer header on every API call, keeping the other headers', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(200, { id: 1 }))
    vi.stubGlobal('fetch', fetchMock)
    saveSession(sessionOf(TEST_USERS.TEACHER))

    await api.createGroupingContext({ name: 'LEI 2026', description: '' })

    const headers = new Headers(fetchMock.mock.calls[0][1].headers)
    expect(headers.get('Authorization')).toBe('Bearer token-teacher')
    expect(headers.get('Content-Type')).toBe('application/json')
  })

  it('signs in without the token of an earlier session, and a failed sign-in keeps that session', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(401, { message: 'Wrong e-mail or password.' }))
    vi.stubGlobal('fetch', fetchMock)
    const earlier = sessionOf(TEST_USERS.TEACHER)
    saveSession(earlier)

    await expect(api.login('teacher1@upt.pt', 'wrong')).rejects.toMatchObject({ status: 401 })

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/auth/login')
    expect(new Headers(init.headers).has('Authorization')).toBe(false)
    expect(getSession()).toEqual(earlier)
  })

  it('ends the session when the API answers 401 to a signed-in request', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(401, { message: 'Sign-in required.' })))
    saveSession(sessionOf(TEST_USERS.ADMIN))

    await expect(api.me()).rejects.toMatchObject({ status: 401 })

    expect(getSession()).toBeNull()
  })

  it('keeps the session in localStorage across reloads, and ignores it once expired', () => {
    const session = sessionOf(TEST_USERS.STUDENT)
    saveSession(session)

    expect(JSON.parse(localStorage.getItem('studymatch.session') ?? 'null')).toEqual(session)

    saveSession({ ...session, expiresAt: new Date(Date.now() - 1000).toISOString() })
    expect(getSession()).toBeNull()
  })
})
