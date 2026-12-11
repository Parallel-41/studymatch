import { fireEvent, render, screen } from '@testing-library/react'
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

describe('StudentSelfAssessment (#182)', () => {
  beforeEach(() => {
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('validates that at least one area changed and saves updated self-assessment levels', async () => {
    const user = userEvent.setup()
    signInAs('STUDENT')
    vi.spyOn(api, 'getSelfAssessment').mockResolvedValue({ levels: { PROG: 70 } })
    const saveSpy = vi.spyOn(api, 'saveSelfAssessment').mockResolvedValue({ levels: { PROG: 70, DB: 85 } })

    renderAt('/autoavaliacao')

    expect(await screen.findByRole('heading', { level: 1, name: 'Autoavaliação' })).toBeInTheDocument()

    await user.click(await screen.findByRole('button', { name: 'Guardar autoavaliação' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Ajuste pelo menos uma área antes de guardar.')
    expect(saveSpy).not.toHaveBeenCalled()

    const dbSlider = screen.getByRole('slider', { name: 'Bases de Dados' })
    fireEvent.change(dbSlider, { target: { value: '85' } })

    await user.click(screen.getByRole('button', { name: 'Guardar autoavaliação' }))

    expect(saveSpy).toHaveBeenCalledWith(1, { levels: { DB: 85 } })
    expect(await screen.findByRole('status')).toHaveTextContent('Autoavaliação guardada com sucesso.')
  })
})
