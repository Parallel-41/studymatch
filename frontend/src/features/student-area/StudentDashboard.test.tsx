import { render, screen } from '@testing-library/react'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api } from '../../api/client'
import { createQueryClient } from '../../app/queryClient'
import { routes } from '../../app/routes'
import { signInAs } from '../../test/auth'

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  return router
}

describe('StudentDashboard (#182)', () => {
  beforeEach(() => {
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('shows profile summary stats and area levels for the signed-in student', async () => {
    signInAs('STUDENT')
    vi.spyOn(api, 'studentProfile').mockResolvedValue({
      areas: [
        { code: 'PROG', name: 'Programming', level: 80, confidence: 0.8 },
        { code: 'DB', name: 'Databases', level: 70, confidence: 0.5 },
        { code: 'WEB', name: 'Web Development', level: null, confidence: 0 },
        { code: 'QUAL', name: 'Software Quality', level: null, confidence: 0 },
        { code: 'MATH', name: 'Mathematics & Logic', level: null, confidence: 0 },
        { code: 'SOFT', name: 'Soft Skills & Teamwork', level: null, confidence: 0 },
      ],
      competencies: [],
    })
    vi.spyOn(api, 'getSelfAssessment').mockResolvedValue({
      levels: { PROG: 85, DB: 65, SOFT: 75 },
    })

    renderAt('/painel')

    expect(await screen.findByRole('heading', { level: 1, name: 'O meu painel' })).toBeInTheDocument()
    expect(await screen.findByText('75 / 100')).toBeInTheDocument()
    expect(screen.getByText('2 / 6')).toBeInTheDocument()
    expect(screen.getByText('3 / 6')).toBeInTheDocument()
    expect(screen.getByText('Alta confiança')).toBeInTheDocument()
    expect(screen.getByText('Média confiança')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Ver perfil completo' })).toHaveAttribute('href', '/perfil')
    expect(screen.getByRole('link', { name: 'Atualizar autoavaliação' })).toHaveAttribute('href', '/autoavaliacao')
  })

  it('forbids teachers from opening the student dashboard', async () => {
    signInAs('TEACHER')
    renderAt('/painel')

    expect(await screen.findByRole('heading', { level: 1, name: 'Sem acesso' })).toBeInTheDocument()
  })
})
