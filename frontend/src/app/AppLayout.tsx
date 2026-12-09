import { useState } from 'react'
import { NavLink, Outlet } from 'react-router'
import { Home, Menu, Network, Users, X, type LucideIcon } from 'lucide-react'
import HealthBadge from '../features/health/HealthBadge'
import { Logo, cx } from '../components/ui'
import { messages } from '../i18n/messages'

type NavItem = { to: string; label: string; icon: LucideIcon; end?: boolean }

const NAV_ITEMS: NavItem[] = [
  { to: '/', label: messages.nav.home, icon: Home, end: true },
  { to: '/alunos', label: messages.nav.students, icon: Users },
  { to: '/contextos', label: messages.nav.contexts, icon: Network },
]

/**
 * The application shell: a sidebar on large screens and a menu button on small ones.
 * The sidebar per role (admin, teacher, student) comes with the sign-in (#180 PR 2).
 */
export function AppLayout() {
  const [menuOpen, setMenuOpen] = useState(false)

  return (
    <div className="min-h-dvh bg-ink-950 font-sans text-fg lg:grid lg:grid-cols-[16rem_1fr]">
      <a
        href="#conteudo"
        className="sr-only focus:not-sr-only focus:absolute focus:top-2 focus:left-2 focus:z-50 focus:rounded-lg focus:bg-accent focus:px-3 focus:py-2 focus:text-accent-ink"
      >
        {messages.app.skipToContent}
      </a>

      <header className="flex items-center justify-between border-b border-line bg-ink-900 px-4 py-3 lg:hidden">
        <Logo />
        <button
          type="button"
          className="grid size-10 cursor-pointer place-items-center rounded-lg border-0 bg-transparent text-fg hover:bg-ink-800"
          aria-expanded={menuOpen}
          aria-controls="menu-principal"
          aria-label={menuOpen ? messages.nav.closeMenu : messages.nav.openMenu}
          onClick={() => setMenuOpen((open) => !open)}
        >
          {menuOpen ? <X size={20} aria-hidden="true" /> : <Menu size={20} aria-hidden="true" />}
        </button>
      </header>

      <aside
        id="menu-principal"
        className={cx(
          'flex-col gap-1 border-line bg-ink-900 p-4 lg:sticky lg:top-0 lg:flex lg:h-dvh lg:border-r',
          menuOpen ? 'flex border-b' : 'hidden',
        )}
      >
        <div className="hidden px-2 pb-6 lg:block">
          <Logo />
        </div>
        <nav aria-label={messages.nav.label}>
          <ul className="m-0 flex list-none flex-col gap-1 p-0">
            {NAV_ITEMS.map(({ to, label, icon: Icon, end }) => (
              <li key={to}>
                <NavLink
                  to={to}
                  end={end}
                  onClick={() => setMenuOpen(false)}
                  className={({ isActive }) =>
                    cx(
                      'flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-semibold no-underline',
                      isActive ? 'bg-accent-soft text-accent' : 'text-muted hover:bg-ink-800 hover:text-fg',
                    )
                  }
                >
                  <Icon size={18} aria-hidden="true" />
                  {label}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
        <div className="mt-auto pt-6">
          <HealthBadge />
        </div>
      </aside>

      <main id="conteudo" tabIndex={-1} className="min-w-0 px-4 py-6 md:px-8 md:py-8">
        <Outlet />
      </main>
    </div>
  )
}
