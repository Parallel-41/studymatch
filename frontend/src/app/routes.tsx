import type { RouteObject } from 'react-router'
import { LoginPage } from '../features/auth/LoginPage'
import { RequireAuth } from '../features/auth/RequireAuth'
import { LandingPage } from '../features/landing/LandingPage'
import { AppLayout } from './AppLayout'
import { PAGE_ROLES } from './navigation'
import {
  ContextsPage,
  NotFoundPage,
  StudentDashboardPage,
  StudentGroupsPage,
  StudentImportPage,
  StudentProfilePage,
  StudentSelfAssessmentPage,
  StudentsPage,
} from './pages'

/** The pages and their addresses (in Portuguese, as the interface). The start page and sign-in are public. */
export const routes: RouteObject[] = [
  { path: 'entrar', element: <LoginPage /> },
  {
    element: <AppLayout />,
    children: [
      { index: true, element: <LandingPage /> },
      {
        path: 'painel',
        element: (
          <RequireAuth roles={PAGE_ROLES.studentArea}>
            <StudentDashboardPage />
          </RequireAuth>
        ),
      },
      {
        path: 'perfil',
        element: (
          <RequireAuth roles={PAGE_ROLES.studentArea}>
            <StudentProfilePage />
          </RequireAuth>
        ),
      },
      {
        path: 'autoavaliacao',
        element: (
          <RequireAuth roles={PAGE_ROLES.studentArea}>
            <StudentSelfAssessmentPage />
          </RequireAuth>
        ),
      },
      {
        path: 'grupos',
        element: (
          <RequireAuth roles={PAGE_ROLES.studentArea}>
            <StudentGroupsPage />
          </RequireAuth>
        ),
      },
      {
        path: 'alunos',
        element: (
          <RequireAuth roles={PAGE_ROLES.students}>
            <StudentsPage />
          </RequireAuth>
        ),
      },
      {
        path: 'importar',
        element: (
          <RequireAuth roles={PAGE_ROLES.imports}>
            <StudentImportPage />
          </RequireAuth>
        ),
      },
      {
        path: 'contextos',
        element: (
          <RequireAuth roles={PAGE_ROLES.contexts}>
            <ContextsPage />
          </RequireAuth>
        ),
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]
