import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api, ApiError, type ImportError } from '../../api/client'
import { createQueryClient } from '../../app/queryClient'
import { routes } from '../../app/routes'
import { expectNoA11yViolations } from '../../test/a11y'
import { signInAs } from '../../test/auth'

const CSV = new File(['number,name\n'], 'alunos.csv', { type: 'text/csv' })
const GOOD = { rows: 2, valid: 2, errors: [] }

const error = (line: number, field: string | null, code: string): ImportError =>
  ({ line, field, code, message: `message of ${code}` })

const rejected = (status: number, details?: unknown) => new ApiError('refused', status, undefined, details)

async function openPage() {
  const router = createMemoryRouter(routes, { initialEntries: ['/importar'] })
  render(
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  await screen.findByRole('heading', { level: 1 })
  return userEvent.setup()
}

async function validate(file = CSV) {
  const user = await openPage()
  await user.upload(screen.getByLabelText('Ficheiro CSV'), file)
  await user.click(screen.getByRole('button', { name: 'Validar' }))
  return user
}

describe('StudentImport (#179)', () => {
  beforeEach(() => {
    signInAs('ADMIN')
    vi.spyOn(api, 'health').mockResolvedValue({ status: 'UP', service: 'studymatch-backend', timestamp: '' })
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('validates and then imports the chosen file', async () => {
    const preview = vi.spyOn(api, 'previewStudentImport').mockResolvedValue(GOOD)
    const importStudents = vi.spyOn(api, 'importStudents').mockResolvedValue({ created: 2 })

    const user = await validate()
    expect(await screen.findByText('2 alunos prontos a importar.')).toBeInTheDocument()
    expect(preview).toHaveBeenCalledWith(CSV)
    expect(importStudents).not.toHaveBeenCalled()

    await user.click(screen.getByRole('button', { name: 'Importar' }))

    expect(await screen.findByText('2 alunos importados.')).toBeInTheDocument()
    expect(importStudents).toHaveBeenCalledWith(CSV)
    expect(screen.queryByRole('button', { name: 'Importar' })).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Ver os alunos' })).toHaveAttribute('href', '/alunos')
  })

  it('shows the initial passwords once, and copies them (#239)', async () => {
    vi.spyOn(api, 'previewStudentImport').mockResolvedValue(GOOD)
    vi.spyOn(api, 'importStudents').mockResolvedValue({
      created: 2,
      initialPasswords: [
        { number: 'a1', email: 'ana@upt.pt', initialPassword: 'Kq7#pZ2mWx9!rT4v' },
        { number: 'a2', email: 'rui@upt.pt', initialPassword: 'Bn3$yH8cLs5@dF1e' },
      ],
    })
    const user = await validate()
    const writeText = vi.spyOn(navigator.clipboard, 'writeText').mockResolvedValue()
    await user.click(await screen.findByRole('button', { name: 'Importar' }))

    const table = await screen.findByRole('table', { name: 'Palavras-passe iniciais' })
    expect(within(table).getByText('Kq7#pZ2mWx9!rT4v')).toBeInTheDocument()
    expect(within(table).getByText('rui@upt.pt')).toBeInTheDocument()
    expect(screen.getByText('Guarde estas palavras-passe agora; não voltam a ser mostradas.')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Copiar' }))
    expect(writeText).toHaveBeenCalledWith(
      'number,email,initialPassword\na1,ana@upt.pt,Kq7#pZ2mWx9!rT4v\na2,rui@upt.pt,Bn3$yH8cLs5@dF1e',
    )
    expect(await screen.findByRole('button', { name: 'Copiado' })).toBeInTheDocument()

    // choosing another file forgets them
    await user.upload(screen.getByLabelText('Ficheiro CSV'), CSV)
    expect(screen.queryByRole('table', { name: 'Palavras-passe iniciais' })).not.toBeInTheDocument()
  })

  it('writes one student in the singular', async () => {
    vi.spyOn(api, 'previewStudentImport').mockResolvedValue({ rows: 1, valid: 1, errors: [] })

    await validate()

    expect(await screen.findByText('1 aluno pronto a importar.')).toBeInTheDocument()
  })

  it('needs a file before it can validate', async () => {
    await openPage()

    expect(screen.getByRole('button', { name: 'Validar' })).toBeDisabled()
  })

  it('lists the errors of each line, in Portuguese, and does not offer to import', async () => {
    vi.spyOn(api, 'previewStudentImport').mockResolvedValue({
      rows: 3,
      valid: 1,
      errors: [error(2, 'email', 'INVALID'), error(3, 'name', 'FORMULA'), error(3, null, 'NEW_CODE')],
    })

    await validate()

    const table = await screen.findByRole('table', { name: 'Erros do ficheiro' })
    const rows = within(table).getAllByRole('row').slice(1).map((row) =>
      within(row).getAllByRole('cell').map((cell) => cell.textContent))
    expect(rows).toEqual([
      ['2', 'E-mail', 'O valor não é válido.'],
      ['3', 'Nome', 'O valor não pode começar por =, +, -, @, tabulação ou mudança de linha.'],
      ['3', '—', 'message of NEW_CODE'],
    ])
    expect(screen.getByRole('alert')).toHaveTextContent('2 de 3 linhas têm erros. Corrija o ficheiro, escolha-o outra vez e valide de novo.')
    expect(screen.queryByRole('button', { name: 'Importar' })).not.toBeInTheDocument()
    await expectNoA11yViolations(document.body)
  })

  it('shows the first 100 errors of a file with many', async () => {
    const errors = Array.from({ length: 130 }, (_, index) => error(index + 2, 'email', 'INVALID'))
    vi.spyOn(api, 'previewStudentImport').mockResolvedValue({ rows: 130, valid: 0, errors })

    await validate()

    expect(within(await screen.findByRole('table')).getAllByRole('row')).toHaveLength(101)
    expect(screen.getByText('E mais 30 erros.')).toBeInTheDocument()
  })

  it.each([
    ['EMPTY_FILE', 1, 'O ficheiro não tem alunos.'],
    ['QUOTES', 4, 'Linha 4: As aspas não estão bem fechadas.'],
  ])('says why the file cannot be read (%s)', async (code, line, text) => {
    vi.spyOn(api, 'previewStudentImport').mockRejectedValue(
      rejected(400, { rows: 0, valid: 0, errors: [error(line, null, code)] }))

    await validate()

    expect(await screen.findByRole('alert')).toHaveTextContent(text)
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('refuses a file over 1 MB without sending it', async () => {
    const preview = vi.spyOn(api, 'previewStudentImport')

    await validate(new File([new Uint8Array(1024 * 1024 + 1)], 'grande.csv', { type: 'text/csv' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('O ficheiro não pode ter mais de 1 MB.')
    expect(preview).not.toHaveBeenCalled()
  })

  it.each([
    [500, 'Não foi possível tratar o ficheiro. Tente de novo.'],
    [409, 'Um dos alunos foi criado entretanto. Valide o ficheiro de novo.'],
  ])('keeps the file and explains an import that fails with %i', async (status, text) => {
    vi.spyOn(api, 'previewStudentImport').mockResolvedValue(GOOD)
    vi.spyOn(api, 'importStudents').mockRejectedValue(rejected(status))

    const user = await validate()
    await user.click(await screen.findByRole('button', { name: 'Importar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(text)
    expect(screen.getByRole('button', { name: 'Validar' })).toBeEnabled()
  })

  it('lists the errors that appear between validating and importing', async () => {
    vi.spyOn(api, 'previewStudentImport').mockResolvedValue(GOOD)
    vi.spyOn(api, 'importStudents').mockRejectedValue(
      rejected(400, { rows: 2, valid: 1, errors: [error(3, 'number', 'ALREADY_EXISTS')] }))

    const user = await validate()
    await user.click(await screen.findByRole('button', { name: 'Importar' }))

    expect(await screen.findByRole('cell', { name: 'Já existe um aluno com este valor.' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Importar' })).not.toBeInTheDocument()
  })

  it('forgets the result when another file is chosen', async () => {
    vi.spyOn(api, 'previewStudentImport').mockResolvedValue(GOOD)

    const user = await validate()
    await screen.findByText('2 alunos prontos a importar.')
    await user.upload(screen.getByLabelText('Ficheiro CSV'), new File(['x'], 'outro.csv', { type: 'text/csv' }))

    expect(screen.queryByText('2 alunos prontos a importar.')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Importar' })).not.toBeInTheDocument()
  })

  it.each(['STUDENT', 'TEACHER'] as const)('is closed to a %s', async (role) => {
    signInAs(role)
    await openPage()

    expect(screen.getByRole('heading', { level: 1, name: 'Sem acesso' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Ficheiro CSV')).not.toBeInTheDocument()
  })
})

describe('import requests', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  const answer = (status: number, body: unknown) => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify(body), { status }))
    vi.stubGlobal('fetch', fetchMock)
    return fetchMock
  }

  it.each([
    ['previewStudentImport', '/api/imports/students/preview', GOOD],
    ['importStudents', '/api/imports/students', { created: 2 }],
  ] as const)('%s sends the file as a form', async (call, path, body) => {
    const fetchMock = answer(200, body)

    expect(await api[call](CSV)).toEqual(body)

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe(path)
    expect(init.method).toBe('POST')
    expect(init.body.get('file').name).toBe('alunos.csv')
    expect(new Headers(init.headers).has('Content-Type')).toBe(false)
  })

  it('keeps the list of errors of a 400', async () => {
    const body = { status: 400, message: 'The file has errors.', rows: 1, valid: 0, errors: [error(2, 'name', 'REQUIRED')] }
    answer(400, body)

    await expect(api.importStudents(CSV)).rejects.toMatchObject({
      status: 400,
      message: 'The file has errors.',
      details: { rows: 1, valid: 0, errors: body.errors },
    })
  })

  it('reports an unreachable server as an ApiError', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    await expect(api.importStudents(CSV)).rejects.toBeInstanceOf(ApiError)
  })
})
