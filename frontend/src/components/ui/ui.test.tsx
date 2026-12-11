import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Users } from 'lucide-react'
import { describe, expect, it, vi } from 'vitest'
import { expectNoA11yViolations } from '../../test/a11y'
import { Badge, Button, Card, Logo, PageHeader, Stat, TextField, cx } from '.'

describe('cx', () => {
  it('joins class names and skips empty values', () => {
    expect(cx('a', false, null, undefined, '', 'b')).toBe('a b')
  })
})

describe('Button', () => {
  it('is a plain button by default, so it never submits a form by accident', async () => {
    const onSubmit = vi.fn((event: Event) => event.preventDefault())
    const user = userEvent.setup()
    render(
      <form onSubmit={(event) => onSubmit(event.nativeEvent)}>
        <Button>Guardar</Button>
      </form>,
    )

    await user.click(screen.getByRole('button', { name: 'Guardar' }))

    expect(screen.getByRole('button')).toHaveAttribute('type', 'button')
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('keeps an explicit type and calls onClick', async () => {
    const onClick = vi.fn()
    const user = userEvent.setup()
    render(<Button type="submit" variant="secondary" icon={Users} onClick={onClick}>Alunos</Button>)

    await user.click(screen.getByRole('button', { name: 'Alunos' }))

    expect(screen.getByRole('button')).toHaveAttribute('type', 'submit')
    expect(onClick).toHaveBeenCalledOnce()
  })

  it('does not react when disabled', async () => {
    const onClick = vi.fn()
    const user = userEvent.setup()
    render(<Button disabled onClick={onClick}>Gerar</Button>)

    await user.click(screen.getByRole('button', { name: 'Gerar' }))

    expect(onClick).not.toHaveBeenCalled()
  })
})

describe('Card', () => {
  it('is a region named by its title, with description and actions', () => {
    render(
      <Card title="Grupos" description="Última formação" actions={<Button>Abrir</Button>}>
        conteúdo
      </Card>,
    )

    const region = screen.getByRole('region', { name: 'Grupos' })
    expect(region).toHaveTextContent('Última formação')
    expect(region).toHaveTextContent('conteúdo')
    expect(screen.getByRole('button', { name: 'Abrir' })).toBeInTheDocument()
  })

  it('is not a named region without a title', () => {
    render(<Card>só conteúdo</Card>)

    expect(screen.queryByRole('region')).not.toBeInTheDocument()
    expect(screen.getByText('só conteúdo')).toBeInTheDocument()
  })
})

describe('Badge', () => {
  it('uses the fixed colour of a competency area when one is given', () => {
    render(<Badge area="DB" tone="bad">DB</Badge>)

    expect(screen.getByText('DB').className).toContain('text-area-db')
    expect(screen.getByText('DB').className).not.toContain('text-bad')
  })

  it('uses the tone otherwise', () => {
    render(<Badge tone="warn">Aviso</Badge>)

    expect(screen.getByText('Aviso').className).toContain('text-warn')
  })
})

describe('PageHeader', () => {
  it('renders the page title as the only h1, with kicker, subtitle and actions', () => {
    render(<PageHeader kicker="Docente" title="Contextos" subtitle="Turmas e formações" actions={<Button>Novo</Button>} />)

    expect(screen.getByRole('heading', { level: 1, name: 'Contextos' })).toBeInTheDocument()
    expect(screen.getAllByRole('heading')).toHaveLength(1)
    expect(screen.getByText('Docente')).toBeInTheDocument()
    expect(screen.getByText('Turmas e formações')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Novo' })).toBeInTheDocument()
  })
})

describe('Stat', () => {
  it('pairs the label with its value', () => {
    render(<Stat label="Alunos" value={34} hint="na base de dados" icon={Users} />)

    expect(screen.getByRole('term')).toHaveTextContent('Alunos')
    expect(screen.getByRole('definition')).toHaveTextContent('34')
    expect(screen.getByText('na base de dados')).toBeInTheDocument()
  })
})

describe('Logo', () => {
  it('always keeps the name for screen readers, also when compact', () => {
    const { rerender } = render(<Logo />)
    expect(screen.getByText('StudyMatch')).toBeVisible()

    rerender(<Logo compact />)
    expect(screen.getByText('StudyMatch')).toHaveClass('sr-only')
  })
})

describe('TextField', () => {
  it('links the label, the hint and the error to the input', () => {
    render(<TextField label="E-mail" hint="O e-mail da universidade" error="E-mail inválido" defaultValue="x" />)

    const input = screen.getByLabelText('E-mail')
    expect(input).toHaveAttribute('aria-invalid', 'true')
    expect(input).toHaveAccessibleDescription('O e-mail da universidade E-mail inválido')
  })

  it('is valid and has no description without hint or error', async () => {
    const user = userEvent.setup()
    render(<TextField label="Nome" />)

    const input = screen.getByLabelText('Nome')
    await user.type(input, 'Ana')

    expect(input).toHaveValue('Ana')
    expect(input).not.toHaveAttribute('aria-invalid')
    expect(input).not.toHaveAttribute('aria-describedby')
  })
})

describe('Base components accessibility (axe, #211)', () => {
  it('has no axe violations with every component on one page', async () => {
    const { container } = render(
      <main>
        <PageHeader kicker="Docente" title="Contextos" subtitle="Turmas e formações" actions={<Button>Novo</Button>} />
        <Logo />
        <Logo compact />
        <Card title="Resumo" description="Estado da turma" actions={<Button variant="secondary" icon={Users}>Alunos</Button>}>
          <Stat label="Alunos" value={34} hint="na base de dados" icon={Users} />
          <Badge area="DB">DB</Badge>
          <Badge tone="warn">Aviso</Badge>
          <Button disabled>Guardar</Button>
        </Card>
        <Card>só conteúdo</Card>
        <form>
          <TextField label="E-mail" hint="O e-mail da universidade" error="E-mail inválido" defaultValue="x" />
          <TextField label="Nome" />
        </form>
      </main>,
    )

    await expectNoA11yViolations(container)
  })
})
