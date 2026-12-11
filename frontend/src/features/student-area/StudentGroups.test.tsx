import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api } from '../../api/client'
import type { StudentGroup } from '../../api/types'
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

/** Student 1 (the signed-in test student) with Carlos (99) and Diana (98) in group 4 of formation 3. */
const groupOf = (contextStatus: StudentGroup['contextStatus']): StudentGroup => ({
  contextId: 7,
  contextName: 'Software Quality Final Project (LEI)',
  contextStatus,
  formationId: 3,
  acceptedAt: '2026-12-11T10:00:00Z',
  groupNumber: 4,
  groupExplanation: 'Covers Programming and Databases.',
  explanation: 'Brings Databases to the group.',
  members: [
    { studentId: 1, number: 'V10-S01', name: 'Ana Ribeiro' },
    { studentId: 99, number: 'V10-S02', name: 'Carlos Sousa' },
    { studentId: 98, number: 'V10-S03', name: 'Diana Costa' },
  ],
})

describe('StudentGroups (#182)', () => {
  beforeEach(() => {
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
    vi.spyOn(api, 'peerReviews').mockResolvedValue([])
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

  it('reviews a group mate, who then shows as already reviewed (#178)', async () => {
    signInAs('STUDENT')
    vi.spyOn(api, 'studentGroups').mockResolvedValue([groupOf('PUBLISHED')])
    const stored = { id: 5, formationId: 3, revieweeId: 99, score: 4, comment: 'Did their part.', createdAt: '' }
    const send = vi.spyOn(api, 'reviewPeer').mockResolvedValue(stored)
    vi.spyOn(api, 'peerReviews').mockResolvedValueOnce([]).mockResolvedValue([stored])
    const user = userEvent.setup()

    renderAt('/grupos')

    const carlos = await screen.findByRole('group', { name: 'Avaliar Carlos Sousa' })
    expect(screen.getByRole('group', { name: 'Avaliar Diana Costa' })).toBeInTheDocument()
    expect(screen.queryByRole('group', { name: 'Avaliar Ana Ribeiro' })).not.toBeInTheDocument()
    await user.selectOptions(within(carlos).getByLabelText('Nota (1 a 5)'), '4')
    await user.type(within(carlos).getByLabelText('Comentário (opcional)'), 'Did their part.')
    await user.click(within(carlos.closest('form')!).getByRole('button', { name: 'Enviar avaliação' }))

    expect(send).toHaveBeenCalledWith(1, { formationId: 3, revieweeId: 99, score: 4, comment: 'Did their part.' })
    expect(await screen.findByText('Já avaliado · 4/5')).toBeInTheDocument()
    expect(screen.queryByRole('group', { name: 'Avaliar Carlos Sousa' })).not.toBeInTheDocument()
  })

  it('shows the error of a refused review', async () => {
    signInAs('STUDENT')
    vi.spyOn(api, 'studentGroups').mockResolvedValue([groupOf('PUBLISHED')])
    vi.spyOn(api, 'reviewPeer').mockRejectedValue(new Error('You already reviewed this group mate.'))
    const user = userEvent.setup()

    renderAt('/grupos')

    const diana = await screen.findByRole('group', { name: 'Avaliar Diana Costa' })
    await user.click(within(diana.closest('form')!).getByRole('button', { name: 'Enviar avaliação' }))

    expect(await within(diana.closest('form')!).findByRole('alert')).toHaveTextContent(
      'You already reviewed this group mate.',
    )
  })

  it('offers no review once the context is closed', async () => {
    signInAs('STUDENT')
    vi.spyOn(api, 'studentGroups').mockResolvedValue([groupOf('CLOSED')])

    renderAt('/grupos')

    expect(
      await screen.findByText('As avaliações entre colegas só estão abertas enquanto o contexto está publicado.'),
    ).toBeInTheDocument()
    expect(screen.getByText('Encerrado')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Enviar avaliação' })).not.toBeInTheDocument()
  })

  it('forbids teachers from opening the page', async () => {
    signInAs('TEACHER')
    renderAt('/grupos')

    expect(await screen.findByRole('heading', { level: 1, name: 'Sem acesso' })).toBeInTheDocument()
  })
})
