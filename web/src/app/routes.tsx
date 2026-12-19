import type { RouteObject } from 'react-router'
import { BankingPage } from '@/features/banking/BankingPage'
import { StatementWindow } from '@/features/banking/StatementWindow'
import { ImportPage } from '@/features/imports/ImportPage'
import { ImportWindow } from '@/features/imports/ImportWindow'
import { CheckWindow } from '@/features/instruments/CheckWindow'
import { InstrumentPage } from '@/features/instruments/InstrumentPage'
import { InstrumentWindow } from '@/features/instruments/InstrumentWindow'
import { TransactionPanel } from '@/features/instruments/TransactionPanel'
import { AccountPage } from '@/features/investments/AccountPage'
import { AccountWindow } from '@/features/investments/AccountWindow'
import { InvestmentsPage } from '@/features/investments/InvestmentsPage'
import { NewAccountWindow } from '@/features/investments/NewAccountWindow'
import { SettingsPage } from '@/features/settings/SettingsPage'
import { TransactionsPage } from '@/features/transactions/TransactionsPage'
import { Layout } from './Layout'
import { DashboardPage } from '@/features/dashboard/DashboardPage'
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
          { path: '/', element: <DashboardPage /> },
          {
            path: '/investments',
            element: <InvestmentsPage />,
            children: [
              { path: 'accounts/new', element: <NewAccountWindow /> },
              { path: 'import', element: <ImportWindow /> },
              { path: 'check', element: <CheckWindow /> },
            ],
          },
          {
            path: '/investments/instruments/:instrumentId',
            element: <InstrumentPage />,
            children: [
              { path: 'edit', element: <InstrumentWindow /> },
              { path: 'transactions/:transactionId', element: <TransactionPanel /> },
            ],
          },
          { path: '/investments/transactions', element: <TransactionsPage /> },
          {
            path: '/investments/accounts/:accountId',
            element: <AccountPage />,
            children: [{ path: 'edit', element: <AccountWindow /> }],
          },
          { path: '/investments/accounts/:accountId/imports/:importId', element: <ImportPage /> },
          { path: '/banking', element: <BankingPage />, children: [{ path: 'import', element: <StatementWindow /> }] },
          { path: '/social', element: <NotBuiltPage name="social" /> },
          { path: '/profile', element: <NotBuiltPage name="profile" /> },
          { path: '/settings', element: <SettingsPage /> },
          { path: '*', element: <NotFoundPage /> },
        ],
      },
    ],
  },
]
