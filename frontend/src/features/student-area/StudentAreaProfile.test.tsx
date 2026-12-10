import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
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

describe('StudentAreaProfile (#182)', () => {
  beforeEach(() => {
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('renders the radar chart, area bars with confidence, and competency explanation', async () => {
    const user = userEvent.setup()
    signInAs('STUDENT')
    vi.spyOn(api, 'studentProfile').mockResolvedValue({
      areas: [
        { code: 'PROG', name: 'Programming', level: 82, confidence: 0.85 },
        { code: 'DB', name: 'Databases', level: 68, confidence: 0.5 },
        { code: 'WEB', name: 'Web Development', level: 74, confidence: 0.7 },
        { code: 'QUAL', name: 'Software Quality', level: null, confidence: 0 },
        { code: 'MATH', name: 'Mathematics & Logic', level: null, confidence: 0 },
        { code: 'SOFT', name: 'Soft Skills & Teamwork', level: null, confidence: 0 },
      ],
      competencies: [
        { code: 'PROG-1', name: 'Algoritmos e Estruturas', areaCode: 'PROG', level: 82, confidence: 'HIGH' },
      ],
    })
    const explainSpy = vi.spyOn(api, 'competencyExplanation').mockResolvedValue({
      level: 82,
      selfAssessmentShare: 25,
      contributions: [
        { courseUnit: 'PROG1', grade: 17, weight: 0.6, recencyFactor: 1, percentageOfLevel: 75 },
      ],
    })

    renderAt('/perfil')

    expect(await screen.findByRole('heading', { level: 1, name: 'O meu perfil de competências' })).toBeInTheDocument()
    expect(await screen.findByRole('img', { name: /Gráfico radar/ })).toBeInTheDocument()
    expect(screen.getByText('82 / 100')).toBeInTheDocument()
    expect(screen.getByText('Algoritmos e Estruturas')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Explicar' }))

    expect(explainSpy).toHaveBeenCalledWith(1, 'PROG-1')
    expect(await screen.findByRole('heading', { level: 2, name: 'Explicação de Algoritmos e Estruturas' })).toBeInTheDocument()
    expect(screen.getByText('PROG1')).toBeInTheDocument()
    expect(screen.getByText('25%')).toBeInTheDocument()
  })

  it('shows an informative message when fewer than 3 areas have data', async () => {
    signInAs('STUDENT')
    vi.spyOn(api, 'studentProfile').mockResolvedValue({
      areas: [
        { code: 'PROG', name: 'Programming', level: 60, confidence: 0.3 },
        { code: 'DB', name: 'Databases', level: null, confidence: 0 },
      ],
      competencies: [],
    })

    renderAt('/perfil')

    expect(await screen.findByText('São necessárias pelo menos 3 áreas com dados para apresentar o gráfico radar.')).toBeInTheDocument()
  })
})
