import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { ApiError } from '../api/client'
import { EmptyState, ErrorState, LoadingState } from './AsyncState'

describe('shared async states', () => {
  it('renders loading and empty messages', () => {
    render(
      <>
        <LoadingState message="Loading students..." />
        <EmptyState message="No students yet." />
      </>,
    )

    expect(screen.getByRole('status')).toHaveTextContent('Loading students...')
    expect(screen.getByText('No students yet.')).toBeInTheDocument()
  })

  it('shows an API error message and calls the retry handler', () => {
    const onRetry = vi.fn()
    render(<ErrorState error={new ApiError('Service unavailable (503)', 503)} onRetry={onRetry} />)

    expect(screen.getByRole('alert')).toHaveTextContent('Service unavailable (503)')
    fireEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }))

    expect(onRetry).toHaveBeenCalledOnce()
  })
})
