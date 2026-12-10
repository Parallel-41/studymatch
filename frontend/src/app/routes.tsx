import type { RouteObject } from 'react-router'
import { LoginPage } from '../features/auth/LoginPage'
import { RequireAuth } from '../features/auth/RequireAuth'
import { LandingPage } from '../features/landing/LandingPage'
import { AppLayout } from './AppLayout'
import { PAGE_ROLES } from './navigation'
import { ContextsPage, NotFoundPage, StudentsPage, TrajectoryPage } from './pages'

/** The pages and their addresses (in Portuguese, as the interface). The start page and sign-in are public. */
export const routes: RouteObject[] = [
  { path: 'entrar', element: <LoginPage /> },
  {
    element: <AppLayout />,
    children: [
      { index: true, element: <LandingPage /> },
      {
        path: 'trajetoria',
        element: (
          <RequireAuth roles={PAGE_ROLES.trajectory}>
            <TrajectoryPage />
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