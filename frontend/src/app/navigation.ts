import {
  GraduationCap, Home, LayoutDashboard, Network, Radar, SlidersHorizontal, Upload, Users, UsersRound, type LucideIcon,
} from 'lucide-react'
import type { Role } from '../api/session'
import { messages } from '../i18n/messages'

/**
- Who opens each page, as in #173 (the API answers 403 for the rest once the switch is on). The admin may do
- everything on the API, so it also opens the teachers' pages.
 */
export const PAGE_ROLES = {
  students: ['ADMIN'],
  imports: ['ADMIN'],
  contexts: ['TEACHER', 'ADMIN'],
  studentArea: ['STUDENT'],
} as const satisfies Record<string, readonly Role[]>

export type NavItem = {
  to: string
  label: string
  icon: LucideIcon
  end?: boolean
  /** Without roles the item is for everyone, signed in or not. */
  roles?: readonly Role[]
}

export const NAV_ITEMS: NavItem[] = [
  { to: '/', label: messages.nav.home, icon: Home, end: true },
  { to: '/painel', label: messages.nav.dashboard, icon: LayoutDashboard, roles: PAGE_ROLES.studentArea },
  { to: '/perfil', label: messages.nav.profile, icon: Radar, roles: PAGE_ROLES.studentArea },
  { to: '/autoavaliacao', label: messages.nav.selfAssessment, icon: SlidersHorizontal, roles: PAGE_ROLES.studentArea },
  { to: '/grupos', label: messages.nav.groups, icon: UsersRound, roles: PAGE_ROLES.studentArea },
  { to: '/trajetoria', label: messages.nav.trajectory, icon: GraduationCap, roles: PAGE_ROLES.studentArea },
  { to: '/alunos', label: messages.nav.students, icon: Users, roles: PAGE_ROLES.students },
  { to: '/importar', label: messages.nav.imports, icon: Upload, roles: PAGE_ROLES.imports },
  { to: '/contextos', label: messages.nav.contexts, icon: Network, roles: PAGE_ROLES.contexts },
]

/** The sidebar of a role; signed out (no role) it keeps only the pages for everyone. */
export const navItemsFor = (role: Role | undefined) =>
  NAV_ITEMS.filter((item) => !item.roles || (role !== undefined && item.roles.includes(role)))

/** Where a role lands after signing in: its first own page, or the start page. */
export const homeFor = (role: Role) => NAV_ITEMS.find((item) => item.roles?.includes(role))?.to ?? '/'
