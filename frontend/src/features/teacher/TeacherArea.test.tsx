import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { api } from '../../api/client'
import { createQueryClient } from '../../app/queryClient'
import { routes } from '../../app/routes'
import { signInAs } from '../../test/auth'
import { messages } from '../../i18n/messages'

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
    signInAs('TEACHER')
  })

  it('summarizes context states and links to context details and recent formations', async () => {
    renderAt('/contextos')

    expect(await screen.findByRole('heading', { level: 1, name: messages.teacher.title })).toBeInTheDocument()
    expect(screen.getByText(messages.teacher.stats.DRAFT)).toBeInTheDocument()
    expect(within(screen.getByRole('region', { name: messages.teacher.contextList }))
      .getByRole('link', { name: /Laboratório de produto/ })).toHaveAttribute('href', '/contextos/1')
    expect(within(screen.getByRole('region', { name: messages.teacher.latest }))
      .getByRole('link', { name: /Formação 42/ })).toHaveAttribute('href', '/contextos/1/formacoes/42')
  })

  it('updates context state and adds a participant constraint', async () => {
    const user = userEvent.setup()
    renderAt('/contextos/1')

    await screen.findByRole('heading', { level: 1, name: 'Laboratório de produto' })
    await user.click(screen.getByRole('button', { name: messages.teacher.contextDetail.publish }))
    expect(await screen.findByText(messages.teacher.contextDetail.stateUpdated)).toBeInTheDocument()
    await user.selectOptions(screen.getByLabelText(messages.teacher.contextDetail.firstStudent), '2')
    await user.selectOptions(screen.getByLabelText(messages.teacher.contextDetail.secondStudent), '4')
    await user.click(screen.getByRole('button', { name: messages.teacher.contextDetail.addConstraint }))
    expect(screen.getByRole('region', { name: messages.teacher.contextDetail.constraints }))
      .toHaveTextContent(/Beatriz Almeida.*Inês Ferreira/)
  })

  it('moves a student between groups and accepts the formation', async () => {
    const user = userEvent.setup()
    renderAt('/contextos/1/formacoes/42')

    await screen.findByRole('heading', { level: 1, name: /Quadro de grupos 42/ })
    await user.selectOptions(screen.getByLabelText(messages.teacher.formation.studentToMove), '1')
    await user.selectOptions(screen.getByLabelText(messages.teacher.formation.destination), '2')
    await user.click(screen.getByRole('button', { name: messages.teacher.formation.move }))
    expect(within(screen.getByRole('region', { name: `${messages.teacher.formation.group} 2` })).getByText('Ana Ribeiro')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: messages.teacher.formation.accept }))
    expect(await screen.findByText(messages.teacher.formation.accepted)).toBeInTheDocument()
  })

})