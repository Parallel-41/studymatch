import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api } from './api/client'
import type { Role } from './api/session'
import { createQueryClient } from './app/queryClient'
import { routes } from './app/routes'
import { expectNoA11yViolations } from './test/a11y'
import { signInAs } from './test/auth'

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  return router
}

describe('App shell and navigation', () => {
  beforeEach(() => {
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
    vi.spyOn(api, 'students').mockResolvedValue([])
    vi.spyOn(api, 'groupingContexts').mockResolvedValue([])
    vi.spyOn(api, 'groupingStudents').mockResolvedValue([])
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('opens on the landing page, in Portuguese, with the three steps', async () => {
    renderAt('/')

    expect(screen.getByRole('heading', { level: 1, name: /Grupos de estudo que se completam/ })).toBeInTheDocument()
    expect(within(screen.getByRole('region', { name: 'Como funciona' })).getAllByRole('listitem')).toHaveLength(3)
    expect(screen.getByRole('link', { name: 'Início' })).toHaveAttribute('aria-current', 'page')
    expect(await screen.findByText('API up')).toBeInTheDocument()
  })

  it('opens the grouping contexts page from the main navigation', async () => {
    const user = userEvent.setup()
    signInAs('TEACHER')
    const router = renderAt('/')
    const nav = screen.getByRole('navigation', { name: 'Navegação principal' })

    await user.click(await within(nav).findByRole('link', { name: 'Contextos' }))

    expect(router.state.location.pathname).toBe('/contextos')
    expect(screen.getByRole('heading', { level: 1, name: 'Contextos de agrupamento' })).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'Grouping contexts' })).toBeInTheDocument()
    expect(within(nav).getByRole('link', { name: 'Contextos' })).toHaveAttribute('aria-current', 'page')
  })

  it('opens the students page from the landing page call to action', async () => {
    const user = userEvent.setup()
    signInAs('ADMIN')
    const router = renderAt('/')

    await user.click(await screen.findByRole('link', { name: 'Ver alunos' }))

    expect(router.state.location.pathname).toBe('/alunos')
    expect(screen.getByRole('heading', { level: 1, name: 'Alunos' })).toBeInTheDocument()
  })

  it('opens and closes the menu on small screens', async () => {
    const user = userEvent.setup()
    signInAs('ADMIN')
    renderAt('/')

    const button = screen.getByRole('button', { name: 'Abrir o menu' })
    expect(button).toHaveAttribute('aria-expanded', 'false')

    await user.click(button)
    expect(screen.getByRole('button', { name: 'Fechar o menu' })).toHaveAttribute('aria-expanded', 'true')

    await user.click(screen.getByRole('link', { name: 'Alunos' }))
    expect(screen.getByRole('button', { name: 'Abrir o menu' })).toHaveAttribute('aria-expanded', 'false')
  })

  it('shows a page in Portuguese for an unknown address, with a way back', async () => {
    const user = userEvent.setup()
    const router = renderAt('/nao-existe')

    expect(screen.getByRole('heading', { level: 1, name: 'Página não encontrada' })).toBeInTheDocument()
    await user.click(screen.getByRole('link', { name: 'Voltar ao início' }))
    expect(router.state.location.pathname).toBe('/')
  })

  it('keeps the mobile top bar inside a landmark (banner), so the product name is reachable by landmarks (#225)', () => {
    renderAt('/')

    // jsdom also counts the page header inside <main> as a banner; browsers do not.
    const banners = screen.getAllByRole('banner')
    expect(banners.some((banner) => within(banner).queryByText('StudyMatch'))).toBe(true)
  })

  it('lets keyboard users skip to the content', async () => {
    signInAs('ADMIN')
    renderAt('/alunos')

    expect(await screen.findByRole('heading', { level: 1, name: 'Alunos' })).toBeInTheDocument()

    expect(screen.getByRole('link', { name: 'Saltar para o conteúdo' })).toHaveAttribute('href', '#conteudo')
    expect(screen.getByRole('main')).toHaveAttribute('id', 'conteudo')
  })
})

describe('App shell accessibility (axe, #211)', () => {
  beforeEach(() => {
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
    vi.spyOn(api, 'students').mockResolvedValue([])
    vi.spyOn(api, 'groupingContexts').mockResolvedValue([])
    vi.spyOn(api, 'groupingStudents').mockResolvedValue([])
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  // The students and contexts pages need a role (#173): signed out, they would only show the sign-in page.
  it.each<{ path: string; title: string; role?: Role }>([
    { path: '/', title: 'Grupos de estudo que se completam' },
    { path: '/alunos', title: 'Alunos', role: 'ADMIN' },
    { path: '/importar', title: 'Importar alunos', role: 'ADMIN' },
    { path: '/contextos', title: 'Contextos de agrupamento', role: 'TEACHER' },
    { path: '/nao-existe', title: 'Página não encontrada' },
  ])('$path has no axe violations', async ({ path, title, role }) => {
    if (role) signInAs(role)
    renderAt(path)
    expect(await screen.findByRole('heading', { level: 1, name: new RegExp(title) })).toBeInTheDocument()
    await screen.findByText('API up')

    await expectNoA11yViolations(document.body)
  })

  it('has no axe violations with the menu open on small screens', async () => {
    const user = userEvent.setup()
    renderAt('/')
    await screen.findByText('API up')

    await user.click(screen.getByRole('button', { name: 'Abrir o menu' }))

    await expectNoA11yViolations(document.body)
  })
})
