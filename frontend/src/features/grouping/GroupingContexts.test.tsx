import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { api } from '../../api/client'
import type { GroupingEligibleStudent } from '../../api/types'
import GroupingContexts from './GroupingContexts'

const student: GroupingEligibleStudent = {
  id: 8,
  number: 'S-008',
  name: 'Marta Lopes',
  email: 'marta@example.pt',
  currentYear: 1,
  coldStart: true,
  profile: {
    areas: [{ code: 'PROG', name: 'Programming', level: null, confidence: 0 }],
    competencies: [],
  },
}

const context = {
  id: 4,
  name: 'Software project teams',
  description: 'Project groups.',
  status: 'DRAFT' as const,
  createdAt: '2026-11-08T10:35:00Z',
  studentIds: [],
}
const anotherContext = { ...context, id: 9, name: 'Design studio teams' }

describe('GroupingContexts', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('lists contexts and shows the selected context student picker', async () => {
    vi.spyOn(api, 'groupingContexts').mockResolvedValue([context])
    vi.spyOn(api, 'groupingContext').mockResolvedValue(context)
    vi.spyOn(api, 'groupingStudents').mockResolvedValue([student])

    render(<MemoryRouter><GroupingContexts /></MemoryRouter>)

    expect(await screen.findByRole('heading', { name: context.name })).toBeInTheDocument()
    expect(screen.getByText('Cold start')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Save participants' })).toBeDisabled()
  })

  it('lets the user select another context and loads its generation history', async () => {
    const user = userEvent.setup()
    vi.spyOn(api, 'groupingContexts').mockResolvedValue([context, anotherContext])
    vi.spyOn(api, 'groupingContext').mockImplementation(async (id) => id === context.id ? context : anotherContext)
    vi.spyOn(api, 'groupingStudents').mockResolvedValue([student])
    const getGenerations = vi.spyOn(api, 'groupGenerations').mockResolvedValue([])

    render(<MemoryRouter><GroupingContexts /></MemoryRouter>)

    expect(await screen.findByRole('heading', { name: context.name, level: 2 })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /Design studio teams/ }))

    expect(await screen.findByRole('heading', { name: anotherContext.name, level: 2 })).toBeInTheDocument()
    await waitFor(() => expect(getGenerations).toHaveBeenLastCalledWith(anotherContext.id))
  })

  it('shows an error when grouping contexts fail to load', async () => {
    vi.spyOn(api, 'groupingContexts').mockRejectedValue(new Error('Contexts unavailable.'))
    vi.spyOn(api, 'groupingStudents').mockResolvedValue([student])

    render(<MemoryRouter><GroupingContexts /></MemoryRouter>)

    expect(await screen.findByRole('alert')).toHaveTextContent('Contexts unavailable.')
    expect(screen.queryByText('Loading contexts...')).not.toBeInTheDocument()
  })

  it('retries loading contexts after a request failure', async () => {
    const user = userEvent.setup()
    const loadContexts = vi.spyOn(api, 'groupingContexts')
      .mockRejectedValueOnce(new Error('Contexts unavailable.'))
      .mockResolvedValueOnce([context])
    vi.spyOn(api, 'groupingStudents').mockResolvedValue([student])
    vi.spyOn(api, 'groupingContext').mockResolvedValue(context)
    vi.spyOn(api, 'groupGenerations').mockResolvedValue([])
    vi.spyOn(api, 'groupingConstraints').mockResolvedValue([])

    render(<MemoryRouter><GroupingContexts /></MemoryRouter>)

    expect(await screen.findByRole('alert')).toHaveTextContent('Contexts unavailable.')
    await user.click(screen.getByRole('button', { name: 'Tentar de novo' }))

    expect(await screen.findByRole('heading', { name: context.name, level: 2 })).toBeInTheDocument()
    expect(loadContexts).toHaveBeenCalledTimes(2)
  })

  it('shows participant API errors instead of displaying demo students', async () => {
    vi.spyOn(api, 'groupingContexts').mockResolvedValue([context])
    vi.spyOn(api, 'groupingContext').mockResolvedValue(context)
    vi.spyOn(api, 'groupingStudents').mockRejectedValue(new Error('Backend unavailable'))

    render(<MemoryRouter><GroupingContexts /></MemoryRouter>)

    expect(await screen.findByRole('alert')).toHaveTextContent('Backend unavailable')
    expect(screen.queryByRole('checkbox', { name: 'Select Ana Ribeiro' })).not.toBeInTheDocument()
  })

  it('creates a context, selects a participant, and saves the selection', async () => {
    const user = userEvent.setup()
    vi.spyOn(api, 'groupingContexts').mockResolvedValue([])
    vi.spyOn(api, 'groupingStudents').mockResolvedValue([student])
    const create = vi.spyOn(api, 'createGroupingContext').mockResolvedValue(context)
    const save = vi.spyOn(api, 'saveGroupingParticipants').mockResolvedValue({ ...context, studentIds: [8] })

    render(<MemoryRouter><GroupingContexts /></MemoryRouter>)

    await user.click(await screen.findByRole('button', { name: 'New context' }))
    await user.type(screen.getByLabelText('Context name'), context.name)
    await user.type(screen.getByLabelText('Context description'), context.description)
    await user.click(screen.getByRole('button', { name: 'Create context' }))

    expect(create).toHaveBeenCalledWith({ name: context.name, description: context.description })
    await user.click(await screen.findByRole('checkbox', { name: 'Select Marta Lopes' }))
    await user.click(screen.getByRole('button', { name: 'Save participants' }))

    expect(save).toHaveBeenCalledWith(context.id, [8])
    expect(await screen.findByText('1 participants')).toBeInTheDocument()
  })
})
