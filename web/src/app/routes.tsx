import type { RouteObject } from 'react-router'
import { AddPropertyWindow } from '@/features/assets/AddPropertyWindow'
import { AssetsPage } from '@/features/assets/AssetsPage'
import { EditPropertyWindow } from '@/features/assets/EditPropertyWindow'
import { PropertyWindow } from '@/features/assets/PropertyWindow'
import { BankAccountWindow } from '@/features/banking/BankAccountWindow'
import { BankingPage } from '@/features/banking/BankingPage'
import { BankTransactionsPage } from '@/features/banking/BankTransactionsPage'
import { BudgetPage } from '@/features/banking/BudgetPage'
import { BudgetWindow } from '@/features/banking/BudgetWindow'
import { ConnectedWindow } from '@/features/banking/ConnectedWindow'
import { ConnectWindow } from '@/features/banking/ConnectWindow'
import { StatementWindow } from '@/features/banking/StatementWindow'
import { PaidBackWindow } from '@/features/banking/PaidBack'
import { OtherAccountsWindow } from '@/features/banking/OtherAccounts'
import { GoalWindow, NewGoalWindow } from '@/features/banking/GoalWindow'
import { RecurringPage } from '@/features/banking/RecurringPage'
import { SortWindow } from '@/features/banking/SortWindow'
import { TransactionPanel as BankTransactionPanel } from '@/features/banking/TransactionPanel'
import { HomePage } from '@/features/home/HomePage'
import { ImportPage } from '@/features/imports/ImportPage'
import { ImportWindow } from '@/features/imports/ImportWindow'
import { CheckWindow } from '@/features/instruments/CheckWindow'
import { InstrumentPage } from '@/features/instruments/InstrumentPage'
import { InstrumentWindow } from '@/features/instruments/InstrumentWindow'
import { TransactionPanel } from '@/features/instruments/TransactionPanel'
import { ListedTransaction, TransactionsPage } from '@/features/instruments/TransactionsPage'
import { AccountPage } from '@/features/investments/AccountPage'
import { AccountWindow } from '@/features/investments/AccountWindow'
import { AddBondsWindow } from '@/features/investments/AddBondsWindow'
import { BondWindow } from '@/features/investments/BondWindow'
import { IncomePage } from '@/features/investments/IncomePage'
import { InvestmentsPage } from '@/features/investments/InvestmentsPage'
import { NewAccountWindow } from '@/features/investments/NewAccountWindow'
import { BanksPage } from '@/features/landing/BanksPage'
import { FeaturesPage } from '@/features/landing/FeaturesPage'
import { QuestionsPage } from '@/features/landing/QuestionsPage'
import { LegalPage } from '@/features/legal/LegalPage'
import { LoginFinished } from '@/features/login/LoginFinished'
import { HouseholdWindow } from '@/features/profile/HouseholdWindow'
import { ProfilePage } from '@/features/profile/ProfilePage'
import { ProfileWindow } from '@/features/profile/ProfileWindow'
import { PeopleWindow } from '@/features/profile/PeopleWindow'
import { BlockWindow, PersonPage } from '@/features/profile/PersonPage'
import { Accounts } from '@/features/settings/Accounts'
import { Categories } from '@/features/settings/Categories'
import { CategoryWindow } from '@/features/settings/CategoryWindow'
import { Colours } from '@/features/settings/Colours'
import { DeleteWindow } from '@/features/settings/DeleteWindow'
import { Household } from '@/features/settings/Household'
import { LanguageAndCurrency } from '@/features/settings/LanguageAndCurrency'
import { RuleWindow } from '@/features/settings/RuleWindow'
import { SettingsPage } from '@/features/settings/SettingsPage'
import { YourData } from '@/features/settings/YourData'
import { NotificationsPage } from '@/features/social/NotificationsPage'
import { PeoplePage } from '@/features/social/PeoplePage'
import { SocialPage } from '@/features/social/SocialPage'
import { WriteWindow } from '@/features/social/WriteWindow'
import { DeletePostWindow, EditPostWindow, PostPage } from '@/features/social/PostPage'
import { finishedAddress } from '@/lib/login'
import { Layout } from './Layout'
import { LoginGate } from './LoginGate'
import { ErrorPage, NotFoundPage } from './pages'

export const routes: RouteObject[] = [
  { path: finishedAddress, element: <LoginFinished />, errorElement: <ErrorPage /> },
  // Anyone can read them, also without a login
  { path: '/features', element: <FeaturesPage />, errorElement: <ErrorPage /> },
  { path: '/banks', element: <BanksPage />, errorElement: <ErrorPage /> },
  { path: '/questions', element: <QuestionsPage />, errorElement: <ErrorPage /> },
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
              { path: '/', element: <HomePage /> },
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
              {
                path: '/investments/transactions',
                element: <TransactionsPage />,
                children: [{ path: ':transactionId', element: <ListedTransaction /> }],
              },
              { path: '/investments/income', element: <IncomePage /> },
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
                  { path: 'sort', element: <SortWindow /> },
                  { path: 'other-accounts', element: <OtherAccountsWindow /> },
                ],
              },
              {
                path: '/banking/transactions',
                element: <BankTransactionsPage />,
                children: [
                  { path: ':transactionId', element: <BankTransactionPanel /> },
                  { path: ':transactionId/paid-back', element: <PaidBackWindow /> },
                ],
              },
              {
                path: '/banking/budget',
                element: <BudgetPage />,
                children: [
                  { path: 'edit', element: <BudgetWindow /> },
                  { path: 'goals/new', element: <NewGoalWindow /> },
                  { path: 'goals/:goalId', element: <GoalWindow /> },
                ],
              },
              { path: '/banking/recurring', element: <RecurringPage /> },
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
              { path: '/social/people', element: <PeoplePage /> },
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
              { path: '/settings/colours', element: <Colours /> },
              { path: '/settings/language', element: <LanguageAndCurrency /> },
              { path: '/settings/accounts', element: <Accounts /> },
              {
                path: '/settings/categories',
                element: <Categories />,
                children: [
                  { path: 'new', element: <CategoryWindow /> },
                  { path: 'rules/new', element: <RuleWindow /> },
                  { path: 'rules/:ruleId', element: <RuleWindow /> },
                  { path: ':categoryId', element: <CategoryWindow /> },
                ],
              },
              { path: '/settings/household', element: <Household /> },
              { path: '/settings/data', element: <YourData />, children: [{ path: 'delete', element: <DeleteWindow /> }] },
              { path: '*', element: <NotFoundPage /> },
            ],
          },
        ],
      },
    ],
  },
]
