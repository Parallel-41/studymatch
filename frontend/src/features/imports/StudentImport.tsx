import { useState, type ChangeEvent } from 'react'
import { useMutation } from '@tanstack/react-query'
import { Link } from 'react-router'
import { api, ApiError, type ImportError, type ImportReport, type InitialPassword } from '../../api/client'
import { Button, Card, TextField } from '../../components/ui'
import { messages } from '../../i18n/messages'

const MAX_BYTES = 1024 * 1024
const MAX_ERRORS_SHOWN = 100
const EXAMPLE = `number,name,email,registrationYear,degreeProgramCode
a2026001,Ana Reis,ana.reis@upt.pt,2026,LEI`

/** The browser draws the button of a file field: here it gets the colours of a secondary button. */
const FILE_FIELD =
  '[&_input]:h-auto [&_input]:p-2 [&_input]:text-sm [&_input::file-selector-button]:mr-3 ' +
  '[&_input::file-selector-button]:cursor-pointer [&_input::file-selector-button]:rounded-md ' +
  '[&_input::file-selector-button]:border-0 [&_input::file-selector-button]:bg-ink-700 ' +
  '[&_input::file-selector-button]:px-3 [&_input::file-selector-button]:py-1.5 ' +
  '[&_input::file-selector-button]:font-semibold [&_input::file-selector-button]:text-fg'

const copy = messages.imports
const CODES: Record<string, string> = copy.codes
const FIELDS: Record<string, string> = copy.fields

/** The API's own text (in English) is only for a code that this page does not know. */
const textOf = (error: ImportError) => CODES[error.code] ?? error.message

/** The list of errors that a refused import carries, if any. */
const reportOf = (error: unknown) =>
  error instanceof ApiError && error.status === 400 ? (error.details as ImportReport | undefined) : undefined

function failureText(error: unknown) {
  const report = reportOf(error)
  if (report) {
    const [first] = report.errors
    return first.line > 1 ? `${copy.line} ${first.line}: ${textOf(first)}` : textOf(first)
  }
  return error instanceof ApiError && error.status === 409 ? copy.conflict : copy.failed
}

function Alert({ children }: { children: string }) {
  return (
    <p className="m-0 rounded-lg border border-bad/40 bg-bad-soft p-3 text-sm text-bad" role="alert">
      {children}
    </p>
  )
}

function ErrorTable({ errors }: { errors: ImportError[] }) {
  const hidden = errors.length - MAX_ERRORS_SHOWN
  return (
    <div className="overflow-x-auto">
      <table className="w-full border-collapse text-left text-sm" aria-label={copy.errorsTitle}>
        <thead>
          <tr className="border-b border-line text-xs uppercase text-muted">
            <th className="py-2.5 pr-4">{copy.line}</th>
            <th className="py-2.5 pr-4">{copy.column}</th>
            <th className="py-2.5">{copy.problem}</th>
          </tr>
        </thead>
        <tbody>
          {errors.slice(0, MAX_ERRORS_SHOWN).map((error) => (
            <tr key={`${error.line}-${error.field}-${error.code}`} className="border-b border-line/60">
              <td className="py-2.5 pr-4 font-semibold text-fg">{error.line}</td>
              <td className="py-2.5 pr-4 text-fg">{error.field ? (FIELDS[error.field] ?? error.field) : '—'}</td>
              <td className="py-2.5 text-muted">{textOf(error)}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {hidden > 0 && <p className="m-0 mt-3 text-sm text-muted">{copy.moreErrors(hidden)}</p>}
    </div>
  )
}

/** The accounts of an import with their initial passwords, shown once and only kept in this page's state (#239). */
function InitialPasswords({ passwords }: { passwords: InitialPassword[] }) {
  const [copied, setCopied] = useState(false)
  const copyAll = async () => {
    const lines = passwords.map((p) => `${p.number},${p.email},${p.initialPassword}`)
    await navigator.clipboard.writeText(['number,email,initialPassword', ...lines].join('\n'))
    setCopied(true)
  }
  return (
    <Card title={copy.passwordsTitle}>
      <div className="mb-4">
        <Alert>{copy.passwordsWarning}</Alert>
      </div>
      <div className="overflow-x-auto">
        <table className="w-full border-collapse text-left text-sm" aria-label={copy.passwordsTitle}>
          <thead>
            <tr className="border-b border-line text-xs uppercase text-muted">
              <th className="py-2.5 pr-4">{copy.fields.number}</th>
              <th className="py-2.5 pr-4">{copy.fields.email}</th>
              <th className="py-2.5">{copy.password}</th>
            </tr>
          </thead>
          <tbody>
            {passwords.map((p) => (
              <tr key={p.number} className="border-b border-line/60">
                <td className="py-2.5 pr-4 text-fg">{p.number}</td>
                <td className="py-2.5 pr-4 text-fg">{p.email}</td>
                <td className="py-2.5 font-mono text-fg">{p.initialPassword}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Button variant="secondary" className="mt-4" onClick={() => void copyAll()}>
        {copied ? copy.copied : copy.copy}
      </Button>
    </Card>
  )
}

/** Choose a CSV file → see its errors, or how many students it has → import them (#179). */
export function StudentImport() {
  const [file, setFile] = useState<File>()
  const preview = useMutation({ mutationFn: (chosen: File) => api.previewStudentImport(chosen) })
  const importing = useMutation({
    mutationFn: (chosen: File) => api.importStudents(chosen),
    onError: () => preview.reset(),
  })

  const tooLarge = file !== undefined && file.size > MAX_BYTES
  const error: unknown = importing.error ?? preview.error
  const refused = reportOf(error)
  const report = refused && refused.rows > 0 ? refused : preview.data
  const invalidRows = report ? report.rows - report.valid : 0

  const choose = (chosen?: File) => {
    setFile(chosen)
    preview.reset()
    importing.reset()
  }

  const validate = (chosen: File) => {
    importing.reset()
    preview.mutate(chosen)
  }

  return (
    <div className="flex flex-col gap-5">
      <Card title={copy.fileTitle} description={copy.fileDescription}>
        <pre
          className="m-0 mb-4 overflow-x-auto rounded-lg bg-ink-850 p-3 text-xs text-muted"
          aria-label={copy.example}
          role="region"
          tabIndex={0}
        >
          {EXAMPLE}
        </pre>
        <div className="flex flex-col items-start gap-4">
          <TextField
            label={copy.file}
            hint={copy.fileHint}
            type="file"
            className={FILE_FIELD}
            accept=".csv,text/csv"
            // A browser refuses a file edited since it was chosen, so choosing it again must count as a change.
            onClick={(event) => {
              event.currentTarget.value = ''
              choose(undefined)
            }}
            onChange={(event: ChangeEvent<HTMLInputElement>) => choose(event.target.files?.[0])}
          />
          {tooLarge && <Alert>{copy.tooLarge}</Alert>}
          <Button
            variant="secondary"
            disabled={!file || tooLarge || preview.isPending || importing.isPending}
            onClick={() => file && validate(file)}
          >
            {preview.isPending ? copy.validating : copy.validate}
          </Button>
        </div>
      </Card>

      {error != null && refused === undefined && <Alert>{failureText(error)}</Alert>}
      {refused?.rows === 0 && <Alert>{failureText(error)}</Alert>}

      {report && invalidRows > 0 && (
        <Card title={copy.errorsTitle}>
          <div className="mb-4">
            <Alert>{copy.withErrors(invalidRows, report.rows)}</Alert>
          </div>
          <ErrorTable errors={report.errors} />
        </Card>
      )}

      {file && report && invalidRows === 0 && !importing.isSuccess && (
        <Card title={copy.readyTitle}>
          <p className="m-0 mb-4 text-sm text-fg" role="status">
            {copy.ready(report.valid)}
          </p>
          <Button disabled={importing.isPending} onClick={() => importing.mutate(file)}>
            {importing.isPending ? copy.importing : copy.import}
          </Button>
        </Card>
      )}

      {importing.isSuccess && (
        <Card title={copy.doneTitle}>
          <p className="m-0 mb-4 text-sm text-ok" role="status">
            {copy.done(importing.data.created)}
          </p>
          <Link to="/alunos" className="font-semibold text-accent">
            {copy.seeStudents}
          </Link>
        </Card>
      )}

      {importing.isSuccess && importing.data.initialPasswords?.length ? (
        <InitialPasswords passwords={importing.data.initialPasswords} />
      ) : null}
    </div>
  )
}
