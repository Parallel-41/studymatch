import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { api } from '../../api/client'
import QuizDialog from './QuizDialog'

describe('QuizDialog', () => {
  it('lists quizzes and opens a quiz dialog', async () => {
    vi.spyOn(api, 'quizzes').mockResolvedValue([
      { id: 1, title: 'Programming fundamentals', areaCode: 'PROG', questions: [] },
    ])

    render(<QuizDialog studentId={7} />)
    await userEvent.click(await screen.findByRole('button', { name: 'Start Programming fundamentals' }))

    expect(screen.getByRole('dialog', { name: 'Programming fundamentals' })).toBeInTheDocument()
  })
})
