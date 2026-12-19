import { useTranslation } from 'react-i18next'
import type { Notice } from './NoticeList'

type Gap = { accountId: string; name: string; importing: boolean; missingOlderTransactions: boolean }

/**
 * Accounts whose amounts aren't there yet, or don't add up: more was sold or paid out than came in. That's either a
 * file read wrong or older transactions missing, so the notice leads to the account's imports and to importing more.
 */
export const useAccountNotices = (accounts: Gap[], linkWithout?: (id: string) => string): Notice[] => {
  const { t } = useTranslation()
  return [
    ...accounts
      .filter(({ importing }) => importing)
      .map(({ accountId, name }) => ({ key: `importing-${accountId}`, text: t('investments.importing', { account: name }) })),
    ...accounts
      .filter(({ missingOlderTransactions }) => missingOlderTransactions)
      .map(({ accountId, name }) => ({
        key: `gap-${accountId}`,
        text: t('investments.missingOlder', { account: name }),
        links: [
          { to: `/investments/accounts/${accountId}`, text: t('investments.seeImports') },
          { to: `/investments/import?account=${accountId}`, text: t('investments.importOlder') },
          ...(linkWithout ? [{ to: linkWithout(accountId), text: t('investments.leaveOut') }] : []),
        ],
      })),
  ]
}
