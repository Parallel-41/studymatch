import { afterEach, describe, expect, it, vi } from 'vitest'
import { api } from './client'

const draft = {
  number: 'PM-1',
  name: 'Postman Student',
  email: 'pm1@example.com',
  registrationYear: 2025,
  degreeProgramCode: 'LEI',
}

const jsonResponse = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

describe('api client — students', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('POSTs the StudentRequest body (registrationYear and degreeProgramCode)', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(201, { id: 9, ...draft, currentYear: 2 }))
    vi.stubGlobal('fetch', fetchMock)

    await api.createStudent(draft)

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/students')
    expect(init.method).toBe('POST')
    expect(JSON.parse(init.body)).toEqual(draft)
  })

  it('PUTs to the student id with the same body', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(200, { id: 9, ...draft, currentYear: 2 }))
    vi.stubGlobal('fetch', fetchMock)

    await api.updateStudent(9, draft)

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/students/9')
    expect(init.method).toBe('PUT')
    expect(JSON.parse(init.body)).toEqual(draft)
  })

  it('throws the API message on a validation error instead of using mocks', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      jsonResponse(400, { status: 400, message: 'registrationYear: registrationYear must be 1900 or later' }),
    ))

    await expect(api.createStudent({ ...draft, registrationYear: 1800 })).rejects.toThrow('registrationYear')
  })

  it('throws the API error when generation history is unavailable', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(502, { message: 'Bad Gateway' })))

    await expect(api.groupGenerations(7)).rejects.toThrow('Bad Gateway')
  })

  it('preserves API validation errors when group generation fails', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      jsonResponse(422, { message: 'This participant count cannot be grouped.' }),
    ))

    await expect(api.generateGroups(7)).rejects.toThrow('This participant count cannot be grouped.')
  })
})

describe('api client — grouping contexts', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  const context = {
    id: 8,
    name: 'Project groups',
    description: 'Teams for the semester project.',
    status: 'DRAFT',
    createdAt: '2026-11-09T10:00:00Z',
    studentIds: [1, 3],
  }

  it('lists and reads contexts from the API', async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(jsonResponse(200, [context]))
      .mockResolvedValueOnce(jsonResponse(200, context))
    vi.stubGlobal('fetch', fetchMock)

    await expect(api.groupingContexts()).resolves.toEqual([context])
    await expect(api.groupingContext(8)).resolves.toEqual(context)
    expect(fetchMock.mock.calls.map(([url]) => url)).toEqual([
      '/api/grouping-contexts',
      '/api/grouping-contexts/8',
    ])
  })

  it('POSTs a new grouping context with its name and description', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(201, context))
    vi.stubGlobal('fetch', fetchMock)

    await api.createGroupingContext({ name: context.name, description: context.description })

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/grouping-contexts')
    expect(init.method).toBe('POST')
    expect(JSON.parse(init.body)).toEqual({ name: context.name, description: context.description })
  })

  it('PUTs the selected student IDs to the participants endpoint', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(200, context))
    vi.stubGlobal('fetch', fetchMock)

    await api.saveGroupingParticipants(8, [1, 3])

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/grouping-contexts/8/participants')
    expect(init.method).toBe('PUT')
    expect(JSON.parse(init.body)).toEqual({ studentIds: [1, 3] })
  })

  it('DELETEs a constraint and accepts a 204 response without a body', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(api.removeGroupingConstraint(8, 12)).resolves.toBeUndefined()

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/grouping-contexts/8/constraints/12',
      { method: 'DELETE' },
    )
  })

  it('marks a student as cold-start when their profile has no evidence confidence', async () => {
    vi.stubGlobal('fetch', vi.fn()
      .mockResolvedValueOnce(jsonResponse(200, [
        { id: 22, number: 'S-22', name: 'New student', email: 'new@example.pt', currentYear: 1 },
      ]))
      .mockResolvedValueOnce(jsonResponse(200, {
        areas: [{ code: 'PROG', name: 'Programming', level: 60, confidence: 0 }],
        competencies: [],
      })))

    const students = await api.groupingStudents()

    expect(students[0]).toMatchObject({ id: 22, coldStart: true })
    expect(students[0].profile.areas[0].level).toBe(60)
  })

  it('throws the API error when eligible students cannot be loaded', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(502, { message: 'Bad Gateway' })))

    await expect(api.groupingStudents()).rejects.toThrow('Bad Gateway')
  })

  it('does not substitute demo students when the backend cannot be reached', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    await expect(api.groupingStudents()).rejects.toThrow('Failed to fetch')
  })
})

describe('api client — formations', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  const formation = {
    id: 32,
    contextId: 7,
    generationId: 19,
    createdAt: '2026-12-11T10:00:00Z',
    acceptedAt: null,
    score: 84.2,
    groups: [],
  }

  it('creates a formation from a generation', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(201, formation))
    vi.stubGlobal('fetch', fetchMock)

    await expect(api.createFormation(7, 19)).resolves.toEqual(formation)
    expect(fetchMock.mock.calls[0][0]).toBe('/api/grouping-contexts/7/formations')
    expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({ generationId: 19 })
  })

  it('loads the selected formation', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(200, formation))
    vi.stubGlobal('fetch', fetchMock)

    await expect(api.groupFormation(7, 32)).resolves.toEqual(formation)
    expect(fetchMock.mock.calls[0][0]).toBe('/api/grouping-contexts/7/formations/32')
  })

  it('returns the updated formation after a successful move', async () => {
    const updated = { ...formation, score: 87.6 }
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(200, updated))
    vi.stubGlobal('fetch', fetchMock)

    await expect(api.moveFormationStudent(7, 32, 12, 2)).resolves.toEqual(updated)
    expect(fetchMock.mock.calls[0][0]).toBe('/api/grouping-contexts/7/formations/32/moves')
    expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({ studentId: 12, toGroup: 2 })
  })

  it('preserves the API message and status when a move is rejected', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(422, { message: 'A restrição impede esta mudança.' })))

    await expect(api.moveFormationStudent(7, 32, 12, 2))
      .rejects.toMatchObject({ message: 'A restrição impede esta mudança.', status: 422 })
  })

  it('preserves the API message and status when accepting a non-ready context', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(409, { message: 'Context must be READY.' })))

    await expect(api.acceptFormation(7, 32))
      .rejects.toMatchObject({ message: 'Context must be READY.', status: 409 })
  })

  it('returns the accepted formation', async () => {
    const accepted = { ...formation, acceptedAt: '2026-12-11T10:05:00Z' }
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(200, accepted))
    vi.stubGlobal('fetch', fetchMock)

    await expect(api.acceptFormation(7, 32)).resolves.toEqual(accepted)
    expect(fetchMock.mock.calls[0][0]).toBe('/api/grouping-contexts/7/formations/32/accept')
  })

  it('marks a context ready', async () => {
    const context = {
      id: 7,
      name: 'Project groups',
      description: '',
      status: 'READY',
      createdAt: '2026-12-11T10:00:00Z',
      studentIds: [],
    }
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(200, context))
    vi.stubGlobal('fetch', fetchMock)

    await expect(api.markGroupingContextReady(7)).resolves.toEqual(context)
    expect(fetchMock.mock.calls[0][0]).toBe('/api/grouping-contexts/7/ready')
  })
})
