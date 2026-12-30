import type { RouteObject } from 'react-router'
import { AddPropertyWindow } from '@/features/assets/AddPropertyWindow'
import { AssetsPage } from '@/features/assets/AssetsPage'
import { EditPropertyWindow } from '@/features/assets/EditPropertyWindow'
import { PropertyWindow } from '@/features/assets/PropertyWindow'
import { BankAccountWindow } from '@/features/banking/BankAccountWindow'
import { BankingPage } from '@/features/banking/BankingPage'
import { BudgetWindow } from '@/features/banking/BudgetWindow'
import { ConnectedWindow } from '@/features/banking/ConnectedWindow'
import { ConnectWindow } from '@/features/banking/ConnectWindow'
import { StatementWindow } from '@/features/banking/StatementWindow'
import { PaidBackWindow } from '@/features/banking/PaidBack'
import { OtherAccountsWindow } from '@/features/banking/OtherAccounts'
import { RecurringWindow } from '@/features/banking/Recurring'
import { SortWindow } from '@/features/banking/SortWindow'
import { TransactionWindow } from '@/features/banking/TransactionWindow'
import { ImportPage } from '@/features/imports/ImportPage'
import { ImportWindow } from '@/features/imports/ImportWindow'
import { CheckWindow } from '@/features/instruments/CheckWindow'
import { InstrumentPage } from '@/features/instruments/InstrumentPage'
import { InstrumentWindow } from '@/features/instruments/InstrumentWindow'
import { TransactionPanel } from '@/features/instruments/TransactionPanel'
import { AccountPage } from '@/features/investments/AccountPage'
import { AccountWindow } from '@/features/investments/AccountWindow'
import { AddBondsWindow } from '@/features/investments/AddBondsWindow'
import { BondWindow } from '@/features/investments/BondWindow'
import { InvestmentsPage } from '@/features/investments/InvestmentsPage'
import { NewAccountWindow } from '@/features/investments/NewAccountWindow'
import { LegalPage } from '@/features/legal/LegalPage'
import { LoginFinished } from '@/features/login/LoginFinished'
import { HouseholdWindow } from '@/features/profile/HouseholdWindow'
import { ProfilePage } from '@/features/profile/ProfilePage'
import { ProfileWindow } from '@/features/profile/ProfileWindow'
import { PeopleWindow } from '@/features/profile/PeopleWindow'
import { BlockWindow, PersonPage } from '@/features/profile/PersonPage'
import { Accounts } from '@/features/settings/Accounts'
import { Categories } from '@/features/settings/Categories'
import { DeleteWindow } from '@/features/settings/DeleteWindow'
import { Display } from '@/features/settings/Display'
import { Household } from '@/features/settings/Household'
import { LoginAndData } from '@/features/settings/LoginAndData'
import { SettingsPage, SettingsTopic } from '@/features/settings/SettingsPage'
import { Sharing } from '@/features/settings/Sharing'
import { NotificationsPage } from '@/features/social/NotificationsPage'
import { SocialPage } from '@/features/social/SocialPage'
import { WriteWindow } from '@/features/social/WriteWindow'
import { DeletePostWindow, EditPostWindow, PostPage } from '@/features/social/PostPage'
import { TransactionsPage } from '@/features/transactions/TransactionsPage'
import { finishedAddress } from '@/lib/login'
import { Layout } from './Layout'
import { LoginGate } from './LoginGate'
import { DashboardPage } from '@/features/dashboard/DashboardPage'
import { GoalWindow, NewGoalWindow } from '@/features/dashboard/GoalWindow'
import { ErrorPage, NotFoundPage } from './pages'

export const routes: RouteObject[] = [
  { path: finishedAddress, element: <LoginFinished />, errorElement: <ErrorPage /> },
  // Anyone can read them, also without a login
  { path: '/privacy', element: <LegalPage document="privacy" />, errorElement: <ErrorPage /> },
  { path: '/terms', element: <LegalPage document="terms" />, errorElement: <ErrorPage /> },
  {
    element: <LoginGate />,
    errorElement: <ErrorPage />,
    children: [
      {
        element: <Layout />,
        errorElement: <ErrorPage />,
        children: [
          {
            // The menu stays when only the page crashes
            errorElement: <ErrorPage />,
            children: [
              {
                element: <DashboardPage />,
                children: [
                  { path: '/', element: null },
                  { path: '/goals/new', element: <NewGoalWindow /> },
                  { path: '/goals/:goalId', element: <GoalWindow /> },
                ],
              },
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
                children: [
                  { path: 'edit', element: <AccountWindow /> },
                  { path: 'bonds/new', element: <AddBondsWindow /> },
                  { path: 'bonds/:purchaseId', element: <BondWindow /> },
                ],
              },
              { path: '/investments/accounts/:accountId/imports/:importId', element: <ImportPage /> },
              {
                path: '/banking',
                element: <BankingPage />,
                children: [
                  { path: 'import', element: <StatementWindow /> },
                  { path: 'connect', element: <ConnectWindow /> },
                  // Where the bank sends the user back. It's registered at Enable Banking, so it can't move.
                  { path: 'connected', element: <ConnectedWindow /> },
                  { path: 'accounts/:accountId/edit', element: <BankAccountWindow /> },
                  { path: 'transactions/:transactionId', element: <TransactionWindow /> },
                  { path: 'transactions/:transactionId/paid-back', element: <PaidBackWindow /> },
                  { path: 'sort', element: <SortWindow /> },
                  { path: 'recurring', element: <RecurringWindow /> },
                  { path: 'budget', element: <BudgetWindow /> },
                  { path: 'other-accounts', element: <OtherAccountsWindow /> },
                ],
              },
              {
                path: '/assets',
                element: <AssetsPage />,
                children: [
                  { path: 'new', element: <AddPropertyWindow /> },
                  { path: ':propertyId', element: <PropertyWindow /> },
                  { path: ':propertyId/edit', element: <EditPropertyWindow /> },
                ],
              },
              { path: '/social', element: <SocialPage />, children: [{ path: 'write', element: <WriteWindow /> }] },
              { path: '/social/notifications', element: <NotificationsPage /> },
              {
                path: '/social/posts/:id',
                element: <PostPage />,
                children: [
                  { path: 'edit', element: <EditPostWindow /> },
                  { path: 'delete', element: <DeletePostWindow /> },
                ],
              },
              {
                path: '/profile',
                element: <ProfilePage />,
                children: [
                  { path: 'edit', element: <ProfileWindow /> },
                  { path: 'followers', element: <PeopleWindow list="followers" /> },
                  { path: 'following', element: <PeopleWindow list="following" /> },
                  { path: 'requests', element: <PeopleWindow list="requests" /> },
                  { path: 'find', element: <PeopleWindow list="find" /> },
                ],
              },
              {
                path: '/people/:handle',
                element: <PersonPage />,
                children: [
                  { path: 'block', element: <BlockWindow /> },
                  { path: 'household', element: <HouseholdWindow /> },
                ],
              },
              { path: '/settings', element: <SettingsPage /> },
              { path: '/settings/display', element: <SettingsTopic topic="display"><Display /></SettingsTopic> },
              { path: '/settings/accounts', element: <SettingsTopic topic="accounts"><Accounts /></SettingsTopic> },
              { path: '/settings/categories', element: <SettingsTopic topic="categories"><Categories /></SettingsTopic> },
              { path: '/settings/sharing', element: <SettingsTopic topic="sharing"><Sharing /></SettingsTopic> },
              { path: '/settings/household', element: <SettingsTopic topic="household"><Household /></SettingsTopic> },
              {
                path: '/settings/data',
                element: <SettingsTopic topic="data"><LoginAndData /></SettingsTopic>,
                children: [{ path: 'delete', element: <DeleteWindow /> }],
              },
              { path: '*', element: <NotFoundPage /> },
            ],
          },
        ],
      },
    ],
  },
]
