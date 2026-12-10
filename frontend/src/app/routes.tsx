import { Outlet, type RouteObject } from 'react-router'
import { LoginPage } from '../features/auth/LoginPage'
import { RequireAuth } from '../features/auth/RequireAuth'
import { LandingPage } from '../features/landing/LandingPage'
import { TeacherDashboardPage } from '../features/teacher/TeacherDashboardPage'
import { TeacherContextPage } from '../features/teacher/TeacherContextPage'
import { FormationBoardPage } from '../features/teacher/FormationBoardPage'
import { AppLayout } from './AppLayout'
import { PAGE_ROLES } from './navigation'
import { NotFoundPage, StudentsPage } from './pages'

/** The pages and their addresses (in Portuguese, as the interface). The start page and sign-in are public. */
export const routes: RouteObject[] = [
  { path: 'entrar', element: <LoginPage /> },
  {
    element: <AppLayout />,
    children: [
      { index: true, element: <LandingPage /> },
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
            <Outlet />
          </RequireAuth>
        ),
        children: [
          { index: true, element: <TeacherDashboardPage /> },
          { path: ':contextId', element: <TeacherContextPage /> },
          { path: ':contextId/formacoes/:formationId', element: <FormationBoardPage /> },
        ],
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]
