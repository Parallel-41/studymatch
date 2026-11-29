import { beforeEach, describe, expect, it, vi } from 'vitest'
import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { SelfAssessmentForm } from './SelfAssessmentForm'
import { api } from '../../api/client'

vi.mock('../../api/client', () => ({
  api: {
    getSelfAssessment: vi.fn(),
    saveSelfAssessment: vi.fn(),
    studentProfile: vi.fn(),
  },
}))

describe('SelfAssessmentForm', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('sends only touched areas (R9) and shows inline confirmation without alert', async () => {
    vi.mocked(api.getSelfAssessment).mockResolvedValue({ levels: {} })
    vi.mocked(api.saveSelfAssessment).mockResolvedValue({ levels: { PROG: 80 } })
    vi.mocked(api.studentProfile).mockResolvedValue({ areas: [], competencies: [] })
    const alertSpy = vi.spyOn(window, 'alert').mockImplementation(() => {})
    const onSavedMock = vi.fn()

    render(<SelfAssessmentForm studentId={1} onSaved={onSavedMock} />)

    await waitFor(() => {
      expect(screen.queryByText('Loading self-assessment...')).toBeNull()
    })

    expect(screen.getAllByText('(No data yet)')).toHaveLength(6)

    const progSlider = screen.getByLabelText(/Programming/i)
    fireEvent.change(progSlider, { target: { value: '80' } })

    fireEvent.click(screen.getByRole('button', { name: 'Save self-assessment' }))

    await waitFor(() => {
      expect(api.saveSelfAssessment).toHaveBeenCalledWith(1, {
        levels: { PROG: 80 },
      })
      expect(screen.getByRole('status')).toHaveTextContent('Self-assessment saved.')
      expect(onSavedMock).toHaveBeenCalled()
    })

    expect(alertSpy).not.toHaveBeenCalled()
    alertSpy.mockRestore()
  })

  it('requires at least one adjusted area before submitting', async () => {
    vi.mocked(api.getSelfAssessment).mockResolvedValue({ levels: {} })

    render(<SelfAssessmentForm studentId={1} />)

    await waitFor(() => {
      expect(screen.queryByText('Loading self-assessment...')).toBeNull()
    })

    fireEvent.click(screen.getByRole('button', { name: 'Save self-assessment' }))

    expect(screen.getByRole('alert')).toHaveTextContent('Adjust at least one area before saving.')
    expect(api.saveSelfAssessment).not.toHaveBeenCalled()
  })

  it('displays an inline error alert when loading fails', async () => {
    vi.mocked(api.getSelfAssessment).mockRejectedValue(new Error('Server unavailable'))

    render(<SelfAssessmentForm studentId={1} />)

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Server unavailable')
    })
  })
})
