import { render, screen, within } from '@testing-library/react'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api } from '../../api/client'
import { createQueryClient } from '../../app/queryClient'
import { routes } from '../../app/routes'
import { signInAs } from '../../test/auth'

function renderAt(path: string) {
  render(
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </QueryClientProvider>,
  )
}

describe('StudentGroups (#182)', () => {
  beforeEach(() => {
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it("shows the student's group with the explanations and the mates by name", async () => {
    const user = signInAs('STUDENT')
    const groups = vi.spyOn(api, 'studentGroups').mockResolvedValue([
      {
        contextId: 7,
        contextName: 'Software Quality Final Project (LEI)',
        contextStatus: 'PUBLISHED',
        formationId: 3,
        acceptedAt: '2026-12-11T10:00:00Z',
        groupNumber: 4,
        groupExplanation: 'Covers Programming and Databases.',
        explanation: 'Brings Databases to the group.',
        members: [
          { studentId: user.studentId!, number: 'V10-S01', name: 'Beatriz Almeida' },
          { studentId: 99, number: 'V10-S02', name: 'Carlos Sousa' },
        ],
      },
    ])

    renderAt('/grupos')

    const card = await screen.findByRole('region', { name: 'Software Quality Final Project (LEI)' })
    expect(groups).toHaveBeenCalledWith(user.studentId)
    expect(within(card).getByText(/Grupo 4 · Publicado a 11 de dezembro de 2026/)).toBeInTheDocument()
    expect(within(card).getByText('Publicado')).toBeInTheDocument()
    expect(within(card).getByText('Covers Programming and Databases.')).toBeInTheDocument()
    expect(within(card).getByText('Brings Databases to the group.')).toBeInTheDocument()
    const mates = within(card).getAllByRole('listitem')
    expect(mates).toHaveLength(2)
    expect(within(mates[0]).getByText('Tu')).toBeInTheDocument()
    expect(within(mates[1]).getByText('Carlos Sousa')).toBeInTheDocument()
    expect(within(mates[1]).queryByText('Tu')).not.toBeInTheDocument()
  })

  it('says when there is no published group yet', async () => {
    signInAs('STUDENT')
    vi.spyOn(api, 'studentGroups').mockResolvedValue([])

    renderAt('/grupos')

    expect(await screen.findByRole('heading', { name: 'Ainda não tens grupos publicados.' })).toBeInTheDocument()
  })

  it('shows the error when the groups cannot be loaded', async () => {
    signInAs('STUDENT')
    vi.spyOn(api, 'studentGroups').mockRejectedValue(new Error('Server unavailable.'))

    renderAt('/grupos')

    // the query client retries once before showing the error
    expect(await screen.findByRole('alert', {}, { timeout: 3000 })).toHaveTextContent('Server unavailable.')
  })

  it('forbids teachers from opening the page', async () => {
    signInAs('TEACHER')
    renderAt('/grupos')

    expect(await screen.findByRole('heading', { level: 1, name: 'Sem acesso' })).toBeInTheDocument()
  })
})
