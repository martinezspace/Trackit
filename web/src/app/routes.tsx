import type { RouteObject } from 'react-router'
import { ImportPage } from '@/features/imports/ImportPage'
import { ImportWindow } from '@/features/imports/ImportWindow'
import { AccountPage } from '@/features/investments/AccountPage'
import { InvestmentsPage } from '@/features/investments/InvestmentsPage'
import { NewAccountWindow } from '@/features/investments/NewAccountWindow'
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
          {
            path: '/investments',
            element: <InvestmentsPage />,
            children: [
              { path: 'accounts/new', element: <NewAccountWindow /> },
              { path: 'import', element: <ImportWindow /> },
            ],
          },
          { path: '/investments/accounts/:accountId', element: <AccountPage /> },
          { path: '/investments/accounts/:accountId/imports/:importId', element: <ImportPage /> },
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
