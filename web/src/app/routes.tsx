import type { RouteObject } from 'react-router'
import { SettingsPage } from '@/features/settings/SettingsPage'
import { Layout } from './Layout'
import { ErrorPage, NotBuiltPage, NotFoundPage } from './pages'

export const routes: RouteObject[] = [
  {
    element: <Layout />,
    errorElement: <ErrorPage />,
    children: [
      {
        // The menu stays when only the page crashes
        errorElement: <ErrorPage />,
        children: [
          { path: '/', element: <NotBuiltPage name="dashboard" /> },
          { path: '/investments', element: <NotBuiltPage name="investments" /> },
          { path: '/banking', element: <NotBuiltPage name="banking" /> },
          { path: '/social', element: <NotBuiltPage name="social" /> },
          { path: '/profile', element: <NotBuiltPage name="profile" /> },
          { path: '/settings', element: <SettingsPage /> },
          { path: '*', element: <NotFoundPage /> },
        ],
      },
    ],
  },
]
