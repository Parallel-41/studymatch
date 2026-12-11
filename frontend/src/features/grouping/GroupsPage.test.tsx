import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api } from '../../api/client'
import { createDemoGeneration } from '../../test/fixtures/group-generations'
import GroupsPage from './GroupsPage'

const renderGroupsPage = (contextId: number) => render(
  <MemoryRouter><GroupsPage contextId={contextId} /></MemoryRouter>,
)

describe('GroupsPage', () => {
  beforeEach(() => {
    vi.spyOn(api, 'groupingContext').mockResolvedValue({
      id: 7,
      name: 'Software project teams',
      description: 'LEI · Semester project',
      status: 'DRAFT',
      createdAt: '2026-08-01T00:00:00Z',
      studentIds: Array.from({ length: 23 }, (_, index) => index + 1),
    })
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('renders 23 students in five groups and shows the group explanation', async () => {
    const generation = createDemoGeneration(2, '2026-11-08T10:35:00Z')
    vi.spyOn(api, 'groupGenerations').mockResolvedValue([
      { id: generation.id, generatedAt: generation.generatedAt, score: generation.score, groupCount: 5 },
    ])
    vi.spyOn(api, 'groupGeneration').mockResolvedValue(generation)

    renderGroupsPage(7)

    expect(await screen.findByText('5 groups · 23 students')).toBeInTheDocument()
    expect(screen.getAllByRole('article', { name: /Group \d/ })).toHaveLength(5)
    expect(screen.getAllByText(/combines strengths across/i)).toHaveLength(5)
    expect(screen.getAllByText(/strong .* contribution to the team/i)).toHaveLength(23)
  })

  it('opens a past generation from the history list', async () => {
    const user = userEvent.setup()
    const newer = createDemoGeneration(2, '2026-11-08T10:35:00Z')
    const older = { ...createDemoGeneration(1, '2026-11-06T14:10:00Z'), score: 70 }
    const getGeneration = vi.spyOn(api, 'groupGeneration').mockImplementation(async (_contextId, generationId) =>
      generationId === older.id ? older : newer,
    )
    vi.spyOn(api, 'groupGenerations').mockResolvedValue([newer, older].map((generation) => ({
      id: generation.id,
      generatedAt: generation.generatedAt,
      score: generation.score,
      groupCount: generation.groups.length,
    })))

    renderGroupsPage(7)

    const previousGeneration = await screen.findByRole('button', { name: /Nov 6, 2026/i })
    await user.click(previousGeneration)

    expect(previousGeneration).toHaveAttribute('aria-pressed', 'true')
    expect(await screen.findByText('70.0')).toBeInTheDocument()
    expect(getGeneration).toHaveBeenLastCalledWith(7, older.id)
  })

  it('generates groups and displays an impossible-split warning from the API', async () => {
    const user = userEvent.setup()
    vi.spyOn(api, 'groupGenerations').mockResolvedValue([])
    vi.spyOn(api, 'generateGroups').mockResolvedValue({
      ...createDemoGeneration(3, '2026-11-09T10:00:00Z'),
      warning: 'Closest split used: one group of 3 and one group of 4.',
    })

    renderGroupsPage(7)
    await user.click(await screen.findByRole('button', { name: 'Generate groups' }))

    expect(await screen.findByRole('status')).toHaveTextContent('Closest split used')
    expect(screen.getByText('5 groups · 23 students')).toBeInTheDocument()
  })

  it('shows an empty state when the context has no previous generations', async () => {
    vi.spyOn(api, 'groupGenerations').mockResolvedValue([])

    renderGroupsPage(7)

    expect(await screen.findByText('No generations yet.')).toBeInTheDocument()
    expect(screen.getByText('Generate groups to see the proposed teams.')).toBeInTheDocument()
  })

  it('shows an accessible error when generation history cannot be loaded', async () => {
    vi.spyOn(api, 'groupGenerations').mockRejectedValue(new Error('History unavailable.'))

    renderGroupsPage(7)

    expect(await screen.findByRole('alert')).toHaveTextContent('History unavailable.')
  })
  it('retries a failed load and displays the groups', async () => {
    const user = userEvent.setup()
    const generation = createDemoGeneration(2, '2026-11-08T10:35:00Z')
    vi.spyOn(api, 'groupGenerations')
      .mockRejectedValueOnce(new Error('History unavailable.'))
      .mockResolvedValueOnce([{
        id: generation.id,
        generatedAt: generation.generatedAt,
        score: generation.score,
        groupCount: generation.groups.length,
      }])
    vi.spyOn(api, 'groupGeneration').mockResolvedValue(generation)

    renderGroupsPage(7)

    expect(await screen.findByRole('alert')).toHaveTextContent('History unavailable.')
    await user.click(screen.getByRole('button', { name: 'Tentar de novo' }))

    expect(await screen.findByText('5 groups · 23 students')).toBeInTheDocument()
  })

  it('clears a load error when the context changes', async () => {
    const groupGenerations = vi.spyOn(api, 'groupGenerations')
      .mockRejectedValueOnce(new Error('History unavailable.'))
      .mockResolvedValueOnce([])
    const { rerender } = render(
      <MemoryRouter><GroupsPage contextId={7} /></MemoryRouter>,
    )

    expect(await screen.findByRole('alert')).toHaveTextContent('History unavailable.')
    rerender(<MemoryRouter><GroupsPage contextId={8} /></MemoryRouter>)

    expect(await screen.findByText('No generations yet.')).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(groupGenerations).toHaveBeenLastCalledWith(8)
  })
})
