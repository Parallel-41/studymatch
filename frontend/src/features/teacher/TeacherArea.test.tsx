import { render, screen, within } from '@testing-library/react'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api } from '../../api/client'
import type { GroupingContext } from '../../api/types'
import { createQueryClient } from '../../app/queryClient'
import { routes } from '../../app/routes'
import { signInAs } from '../../test/auth'
import { messages } from '../../i18n/messages'

const contexts: GroupingContext[] = [
  {
    id: 1,
    name: 'Laboratório de produto',
    description: 'Equipas para o projeto interdisciplinar.',
    status: 'READY',
    createdAt: '2026-12-01T10:00:00Z',
    studentIds: [],
  },
  {
    id: 2,
    name: 'Projeto de bases de dados',
    description: 'Modelação e implementação de dados.',
    status: 'DRAFT',
    createdAt: '2026-12-01T10:00:00Z',
    studentIds: [],
  },
]

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  return router
}

describe('teacher area routes', () => {
  beforeEach(() => {
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
    vi.spyOn(api, 'groupingContexts').mockResolvedValue(contexts)
    vi.spyOn(api, 'groupingContext').mockImplementation(async (id) => {
      const context = contexts.find((item) => item.id === id)
      if (!context) throw new Error('Context not found.')
      return context
    })
    vi.spyOn(api, 'groupingStudents').mockResolvedValue([])
    vi.spyOn(api, 'groupingConstraints').mockResolvedValue([])
    vi.spyOn(api, 'groupGenerations').mockResolvedValue([])
    signInAs('TEACHER')
  })

  afterEach(() => vi.restoreAllMocks())

  it('summarizes API contexts and links to real context details', async () => {
    renderAt('/contextos')

    expect(await screen.findByRole('heading', { level: 1, name: messages.teacher.title })).toBeInTheDocument()
    expect(screen.getByText(messages.teacher.stats.DRAFT)).toBeInTheDocument()
    const contextList = within(screen.getByRole('region', { name: messages.teacher.contextList }))
    expect(contextList.getByRole('link', { name: /Laboratório de produto/ })).toHaveTextContent(messages.teacher.states.READY)
    expect(contextList.getByRole('link', { name: /Projeto de bases de dados/ })).toHaveTextContent(messages.teacher.states.DRAFT)
    expect(contextList.getByRole('link', { name: /Laboratório de produto/ })).toHaveAttribute('href', '/contextos/1')
    expect(within(screen.getByRole('region', { name: messages.teacher.latest }))
      .getByText(messages.teacher.noGenerations)).toBeInTheDocument()
  })

  it('opens the real grouping flow for the selected context', async () => {
    renderAt('/contextos/2')

    expect(await screen.findByRole('heading', { level: 3, name: 'Projeto de bases de dados' })).toBeInTheDocument()
    expect(screen.getByText('Grouping contexts')).toBeInTheDocument()
  })

})
