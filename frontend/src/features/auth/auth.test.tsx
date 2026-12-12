import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError, api } from '../../api/client'
import { getSession, type Role } from '../../api/session'
import { createQueryClient } from '../../app/queryClient'
import { routes } from '../../app/routes'
import { TEST_USERS, sessionOf, signInAs } from '../../test/auth'

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  return router
}

async function signInThroughForm(email: string, password = 'studymatch') {
  const user = userEvent.setup()
  await user.type(screen.getByLabelText('E-mail'), email)
  await user.type(screen.getByLabelText('Palavra-passe'), password)
  await user.click(screen.getByRole('button', { name: 'Entrar' }))
}

const sidebar = () => screen.getByRole('navigation', { name: 'Navegação principal' })

describe('sign-in, session and sidebar per role (#180 PR 2)', () => {
  beforeEach(() => {
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
    vi.spyOn(api, 'students').mockResolvedValue([])
    vi.spyOn(api, 'groupingContexts').mockResolvedValue([])
    vi.spyOn(api, 'groupingStudents').mockResolvedValue([])
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('sends a signed-out user to the sign-in page and back to the page they asked for', async () => {
    const teacher = TEST_USERS.TEACHER
    const login = vi.spyOn(api, 'login').mockResolvedValue(sessionOf(teacher))
    const router = renderAt('/contextos')

    expect(await screen.findByRole('heading', { level: 1, name: 'Entrar' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/entrar')

    await signInThroughForm(' teacher1@upt.pt ')

    expect(login).toHaveBeenCalledWith('teacher1@upt.pt', 'studymatch')
    expect(await screen.findByRole('heading', { level: 1, name: 'Formação de grupos' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/contextos')
    expect(getSession()?.token).toBe('token-teacher')
  })

  it.each<[Role, string]>([
    ['ADMIN', '/alunos'],
    ['TEACHER', '/contextos'],
    ['STUDENT', '/painel'],
  ])('takes a %s straight from the sign-in page to %s', async (role, landing) => {
    vi.spyOn(api, 'login').mockResolvedValue(sessionOf(TEST_USERS[role]))
    const router = renderAt('/entrar')

    await signInThroughForm(TEST_USERS[role].email)

    await vi.waitFor(() => expect(router.state.location.pathname).toBe(landing))
  })

  it.each([
    [401, 'E-mail ou palavra-passe incorretos.'],
    [429, 'Demasiadas tentativas falhadas: a conta ficou bloqueada. Tente de novo daqui a alguns minutos.'],
    [500, 'Não foi possível contactar o servidor. Tente de novo.'],
  ])('explains a failed sign-in (HTTP %i) and stays on the page', async (status, message) => {
    vi.spyOn(api, 'login').mockRejectedValue(new ApiError('Wrong e-mail or password.', status))
    const router = renderAt('/entrar')

    await signInThroughForm('admin@upt.pt', 'wrong')

    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(router.state.location.pathname).toBe('/entrar')
    expect(getSession()).toBeNull()
    expect(screen.getByRole('button', { name: 'Entrar' })).toBeEnabled()
  })

  it.each<[Role, string[]]>([
    ['ADMIN', ['Início', 'Alunos', 'Importar', 'Contextos']],
    ['TEACHER', ['Início', 'Contextos']],
    ['STUDENT', ['Início', 'Painel', 'Perfil', 'Autoavaliação', 'Os meus grupos', 'Percurso']],
  ])('shows the sidebar of a %s, with their name and role', async (role, links) => {
    const user = signInAs(role)
    renderAt('/')

    expect(await screen.findByText(user.name)).toBeInTheDocument()
    expect(screen.getByText({ ADMIN: 'Administrador', TEACHER: 'Docente', STUDENT: 'Aluno' }[role])).toBeInTheDocument()
    expect(within(sidebar()).getAllByRole('link').map((link) => link.textContent)).toEqual(links)
  })

  it('shows only the start page and the way in to a signed-out user', () => {
    renderAt('/')

    expect(within(sidebar()).getAllByRole('link').map((link) => link.textContent)).toEqual(['Início'])
    expect(screen.getAllByRole('link', { name: 'Entrar' })).toHaveLength(2)
    expect(screen.queryByRole('link', { name: 'Formar grupos' })).not.toBeInTheDocument()
  })

  it('tells a user whose role may not open a page that they have no access', async () => {
    signInAs('STUDENT')
    renderAt('/alunos')

    expect(await screen.findByRole('heading', { level: 1, name: 'Sem acesso' })).toBeInTheDocument()
    expect(api.students).not.toHaveBeenCalled()
  })

  it('signs out: ends the session on the server and in the browser, and goes to the start page', async () => {
    const user = userEvent.setup()
    const logout = vi.spyOn(api, 'logout').mockResolvedValue()
    signInAs('ADMIN')
    const router = renderAt('/alunos')

    await user.click(await screen.findByRole('button', { name: 'Sair' }))

    expect(logout).toHaveBeenCalledOnce()
    expect(getSession()).toBeNull()
    await vi.waitFor(() => expect(router.state.location.pathname).toBe('/'))
    expect(within(sidebar()).getAllByRole('link').map((link) => link.textContent)).toEqual(['Início'])
  })

  it('offers to try again when the session cannot be confirmed', async () => {
    const user = userEvent.setup()
    signInAs('ADMIN')
    vi.mocked(api.me).mockRejectedValueOnce(new ApiError('Service unavailable', 503))
    renderAt('/alunos')

    await user.click(await screen.findByRole('button', { name: 'Tentar de novo' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Alunos' })).toBeInTheDocument()
  })
})
