import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api, ApiError } from '../../api/client'
import type { Trajectory } from '../../api/types'
import { createQueryClient } from '../../app/queryClient'
import { routes } from '../../app/routes'
import { signInAs } from '../../test/auth'

function openPage() {
  render(
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: ['/trajetoria'] })} />
    </QueryClientProvider>,
  )
}

const TRAJECTORY: Trajectory = {
  summary: { completedEcts: 12, weightedAverage: 15.5, passedUnits: 2, inProgressUnits: 1 },
  years: [
    {
      academicYear: '2025/26',
      semesters: [
        {
          semester: 1,
          enrolments: [
            {
              id: 3, courseUnitCode: 'DB1', courseUnitName: 'Bases de Dados I', curricularYear: 1, semester: 1, ects: 6,
              academicYear: '2025/26', status: 'PASSED', withdrawnAt: null, finalGrade: 14,
              attempts: [
                { id: 4, season: 'NORMAL', grade: 8, date: '2026-01-20' },
                { id: 5, season: 'RECURSO', grade: 14, date: '2026-02-10' },
              ],
            },
            {
              id: 6, courseUnitCode: 'QS', courseUnitName: 'Qualidade de Software', curricularYear: 3, semester: 1, ects: 6,
              academicYear: '2025/26', status: 'ENROLLED', withdrawnAt: null, finalGrade: null, attempts: [],
            },
          ],
        },
      ],
    },
  ],
}

describe('StudentTrajectory (#176)', () => {
  beforeEach(() => {
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it("shows the student's own trajectory per year and semester, read only", async () => {
    const user = signInAs('STUDENT')
    const trajectory = vi.spyOn(api, 'studentTrajectory').mockResolvedValue(TRAJECTORY)

    openPage()

    const table = await screen.findByRole('table', { name: '1.º semestre' })
    expect(trajectory).toHaveBeenCalledWith(user.studentId)
    expect(screen.getByText('15,5')).toBeInTheDocument()
    const [, passed, enrolled] = within(table).getAllByRole('row')
    expect(within(passed).getByText('DB1 · Bases de Dados I')).toBeInTheDocument()
    expect(within(passed).getByText('Aprovado')).toBeInTheDocument()
    expect(within(passed).getByText('Normal 8 · Recurso 14')).toBeInTheDocument()
    expect(within(enrolled).getByText('Inscrito')).toBeInTheDocument()
    expect(within(enrolled).getByText('Sem tentativas')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /inscrever|anular|tentativa/i })).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Percurso' })).toHaveAttribute('href', '/trajetoria')
  })

  it('says so when there are no enrolments yet', async () => {
    signInAs('STUDENT')
    vi.spyOn(api, 'studentTrajectory').mockResolvedValue({
      summary: { completedEcts: 0, weightedAverage: null, passedUnits: 0, inProgressUnits: 0 },
      years: [],
    })

    openPage()

    expect(await screen.findByText('Ainda não tens inscrições registadas.')).toBeInTheDocument()
    expect(screen.getByText('—')).toBeInTheDocument()
  })

  it('shows the error and asks again on retry', { timeout: 10_000 }, async () => {
    signInAs('STUDENT')
    const trajectory = vi.spyOn(api, 'studentTrajectory')
      // one rejection for the first request and one for the retry of the query client
      .mockRejectedValueOnce(new ApiError('Student 1 not found.', 404))
      .mockRejectedValueOnce(new ApiError('Student 1 not found.', 404))
      .mockResolvedValue(TRAJECTORY)

    openPage()

    expect(await screen.findByRole('alert', {}, { timeout: 4000 })).toHaveTextContent('Student 1 not found.')
    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }))
    expect(await screen.findByRole('table', { name: '1.º semestre' })).toBeInTheDocument()
    expect(trajectory).toHaveBeenCalledTimes(3)
  })

  it('is only for students', async () => {
    signInAs('ADMIN')
    const trajectory = vi.spyOn(api, 'studentTrajectory')

    openPage()

    expect(await screen.findByRole('heading', { level: 1 })).not.toHaveTextContent('Percurso académico')
    expect(trajectory).not.toHaveBeenCalled()
  })
})
