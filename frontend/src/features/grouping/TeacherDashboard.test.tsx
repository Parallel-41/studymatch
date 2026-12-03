import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import TeacherDashboard from './TeacherDashboard'

describe('TeacherDashboard', () => {
  it('shows context and participant totals plus the latest context', () => {
    render(<TeacherDashboard contexts={[
      { id: 1, name: 'Sprint 1', description: '', createdAt: '2026-12-01T10:00:00Z', studentIds: [1, 2] },
      { id: 2, name: 'Sprint 2', description: '', createdAt: '2026-12-03T10:00:00Z', studentIds: [3] },
    ]} />)

    expect(screen.getByLabelText('Teacher dashboard')).toBeInTheDocument()
    expect(screen.getByText('2')).toBeInTheDocument()
    expect(screen.getByText('3')).toBeInTheDocument()
    expect(screen.getByText('Sprint 2')).toBeInTheDocument()
  })
})
