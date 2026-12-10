import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import type { ReactElement } from 'react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { api } from '../../api/client'
import type { TrajectoryResponse } from '../../api/types'
import { clearSession, saveSession } from '../../api/session'
import TrajectoryView from './TrajectoryView'

vi.mock('../../api/client', async () => {
  const actual = await vi.importActual<typeof import('../../api/client')>('../../api/client')
  return {
    ...actual,
    api: {
      ...actual.api,
      me: vi.fn(),
      courseUnits: vi.fn(),
      studentTrajectory: vi.fn(),
      createEnrolment: vi.fn(),
      withdrawEnrolment: vi.fn(),
      addEnrolmentAttempt: vi.fn(),
    },
  }
})

function renderWithClient(ui: ReactElement) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  })
  return render(<QueryClientProvider client={queryClient}>{ui}</QueryClientProvider>)
}

const sampleTrajectory: TrajectoryResponse = {
  summary: {
    completedEcts: 12,
    weightedAverage: 16.5,
    passedUnits: 2,
    inProgressUnits: 1,
  },
  years: [
    {
      academicYear: '2025/26',
      semesters: [
        {
          semester: 1,
          enrolments: [
            {
              id: 101,
              courseUnitCode: 'DB1',
              courseUnitName: 'Databases I',
              curricularYear: 2,
              semester: 1,
              ects: 6,
              academicYear: '2025/26',
              status: 'PASSED',
              withdrawnAt: null,
              finalGrade: 17,
              attempts: [{ id: 1, season: 'NORMAL', grade: 17, date: '2026-02-01' }],
            },
          ],
        },
      ],
    },
  ],
}

describe('TrajectoryView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    clearSession()
    vi.mocked(api.me).mockResolvedValue({
      email: 'student@upt.pt',
      name: 'Student One',
      role: 'STUDENT',
      studentId: 7,
    })
    vi.mocked(api.courseUnits).mockResolvedValue([
      { code: 'DB1', name: 'Databases I', curricularYear: 2, semester: 1, ects: 6 },
      { code: 'PROG1', name: 'Programming I', curricularYear: 1, semester: 1, ects: 6 },
    ])
  })

  it('renders trajectory summary, enrolments, and attempts for the signed-in student', async () => {
    saveSession({
      token: 'student-token',
      expiresAt: new Date(Date.now() + 3600_000).toISOString(),
      user: { email: 'student@upt.pt', name: 'Student One', role: 'STUDENT', studentId: 7 },
    })
    vi.mocked(api.studentTrajectory).mockResolvedValue(sampleTrajectory)

    renderWithClient(<TrajectoryView />)

    await waitFor(() => {
      expect(api.studentTrajectory).toHaveBeenCalledWith(7)
    })

    expect(screen.getByText('12')).toBeInTheDocument()
    expect(screen.getByText('16.50')).toBeInTheDocument()
    expect(await screen.findByRole('cell', { name: /DB1 — Databases I/i })).toBeInTheDocument()
    expect(screen.getByText('NORMAL: 17 (2026-02-01)')).toBeInTheDocument()
  })

  it('shows an empty message when the student has no enrolments', async () => {
    vi.mocked(api.studentTrajectory).mockResolvedValue({
      summary: { completedEcts: 0, weightedAverage: null, passedUnits: 0, inProgressUnits: 0 },
      years: [],
    })

    renderWithClient(<TrajectoryView studentId={7} />)

    expect(await screen.findByText('No academic enrolments recorded.')).toBeInTheDocument()
  })

  it('shows an alert when loading trajectory fails', async () => {
    vi.mocked(api.studentTrajectory).mockRejectedValue(new Error('Forbidden (403)'))

    renderWithClient(<TrajectoryView studentId={7} />)

    expect(await screen.findByRole('alert')).toHaveTextContent('Forbidden (403)')
  })

  it('creates an enrolment and reloads trajectory', async () => {
    const user = userEvent.setup()
    vi.mocked(api.studentTrajectory).mockResolvedValue(sampleTrajectory)
    vi.mocked(api.createEnrolment).mockResolvedValue({
      id: 102,
      courseUnitCode: 'PROG1',
      courseUnitName: 'Programming I',
      curricularYear: 1,
      semester: 1,
      ects: 6,
      academicYear: '2026/27',
      status: 'ENROLLED',
      withdrawnAt: null,
      finalGrade: null,
      attempts: [],
    })

    renderWithClient(<TrajectoryView studentId={7} />)
    await screen.findByRole('cell', { name: /DB1 — Databases I/i })

    const yearInput = screen.getByLabelText('Enrolment academic year')
    await user.clear(yearInput)
    await user.type(yearInput, '2026/27')
    await user.click(screen.getByRole('button', { name: 'Enroll' }))

    await waitFor(() => {
      expect(api.createEnrolment).toHaveBeenCalledWith(7, {
        courseUnitCode: 'DB1',
        academicYear: '2026/27',
      })
      expect(api.studentTrajectory).toHaveBeenCalledTimes(2)
    })
  })
})