import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError, api } from '../../api/client'
import type { GroupFormation } from '../../api/types'
import { messages } from '../../i18n/messages'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { FormationBoardPage } from './FormationBoardPage'

const formation: GroupFormation = {
  id: 32,
  contextId: 7,
  generationId: 19,
  createdAt: '2026-12-11T10:00:00Z',
  acceptedAt: null,
  score: 84.2,
  groups: [
    {
      id: null,
      number: 1,
      score: 82.4,
      areas: [],
      explanation: 'A balanced group.',
      members: [{ studentId: 12, number: 'S-012', name: 'Ana Ribeiro', areas: [], explanation: 'Adds programming.' }],
    },
    {
      id: null,
      number: 2,
      score: 86,
      areas: [],
      explanation: 'A complementary group.',
      members: [{ studentId: 13, number: 'S-013', name: 'Bruno Silva', areas: [], explanation: 'Adds analysis.' }],
    },
  ],
}

function renderPage() {
  const router = createMemoryRouter(
    [{ path: '/contextos/:contextId/formacoes/:formationId', element: <FormationBoardPage /> }],
    { initialEntries: ['/contextos/7/formacoes/32'] },
  )
  render(<RouterProvider router={router} />)
}

async function selectAndMove(user: ReturnType<typeof userEvent.setup>) {
  const copy = messages.grouping.formationBoard
  await user.selectOptions(await screen.findByLabelText(copy.student), '12')
  await user.selectOptions(screen.getByLabelText(copy.destination), '2')
  await user.click(screen.getByRole('button', { name: copy.move }))
}

describe('FormationBoardPage', () => {
  beforeEach(() => {
    vi.spyOn(api, 'groupFormation').mockResolvedValue(formation)
  })

  afterEach(() => vi.restoreAllMocks())

  it('updates the displayed total score from a successful move response', async () => {
    const user = userEvent.setup()
    vi.spyOn(api, 'moveFormationStudent').mockResolvedValue({ ...formation, score: 87.6 })
    renderPage()

    await selectAndMove(user)

    expect(await screen.findByText('87.6 / 100')).toBeInTheDocument()
    expect(api.moveFormationStudent).toHaveBeenCalledWith(7, 32, 12, 2)
  })

  it('shows the API message when a move is rejected with 422', async () => {
    const user = userEvent.setup()
    vi.spyOn(api, 'moveFormationStudent').mockRejectedValue(
      new ApiError('A restrição impede esta mudança.', 422),
    )
    renderPage()

    await selectAndMove(user)

    expect(await screen.findByRole('alert')).toHaveTextContent('A restrição impede esta mudança.')
    expect(screen.getByText('84.2 / 100')).toBeInTheDocument()
  })

  it('disables move controls after the formation is accepted', async () => {
    vi.spyOn(api, 'groupFormation').mockResolvedValue({ ...formation, acceptedAt: '2026-12-11T10:05:00Z' })
    renderPage()

    expect(await screen.findByRole('combobox', { name: messages.grouping.formationBoard.student })).toBeDisabled()
    expect(screen.getByRole('combobox', { name: messages.grouping.formationBoard.destination })).toBeDisabled()
    expect(screen.getByRole('button', { name: messages.grouping.formationBoard.move })).toBeDisabled()
  })

  it('offers to mark the context ready after a 409 and accepts after readiness', async () => {
    const user = userEvent.setup()
    const accept = vi.spyOn(api, 'acceptFormation')
      .mockRejectedValueOnce(new ApiError('Context must be READY.', 409))
      .mockResolvedValueOnce({ ...formation, acceptedAt: '2026-12-11T10:05:00Z' })
    vi.spyOn(api, 'markGroupingContextReady').mockResolvedValue({
      id: 7,
      name: 'Project groups',
      description: '',
      createdAt: formation.createdAt,
      studentIds: [12, 13],
      status: 'DRAFT',
    })
    renderPage()

    await user.click(await screen.findByRole('button', { name: messages.grouping.formationBoard.accept }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Context must be READY.')
    await user.click(screen.getByRole('button', { name: messages.grouping.formationBoard.markReady }))
    expect(api.markGroupingContextReady).toHaveBeenCalledWith(7)
    expect(await screen.findByText(messages.grouping.formationBoard.ready)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: messages.grouping.formationBoard.accept }))

    expect(await screen.findByText(messages.grouping.formationBoard.accepted)).toBeInTheDocument()
    expect(accept).toHaveBeenCalledTimes(2)
  })
})
