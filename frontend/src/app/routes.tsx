import type { RouteObject } from 'react-router'
import { LandingPage } from '../features/landing/LandingPage'
import { AppLayout } from './AppLayout'
import { ContextsPage, NotFoundPage, StudentsPage } from './pages'

/** The pages and their addresses (in Portuguese, as the interface). */
export const routes: RouteObject[] = [
  {
    element: <AppLayout />,
    children: [
      { index: true, element: <LandingPage /> },
      { path: 'alunos', element: <StudentsPage /> },
      { path: 'contextos', element: <ContextsPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]
