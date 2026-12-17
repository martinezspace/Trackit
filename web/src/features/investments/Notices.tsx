import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { useInstruments } from '@/api/instruments'
import { NoticeList, type Notice } from '@/components/NoticeList'
import { isHeld, type AccountRow } from './rows'

type Props = {
  accounts: AccountRow[]
  /** The page without an account. Missing when only one is shown. */
  linkWithout?: (id: string) => string
}

export const Notices = ({ accounts, linkWithout }: Props) => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const unconfirmed = (useInstruments().data ?? []).filter(({ confirmed }) => !confirmed).length

  const holdings = accounts.flatMap((account) => account.holdings).filter(isHeld)
  const withoutPrice = [...new Set(holdings.filter(({ price }) => price === null).map(({ name }) => name))]
  const fromTrades = new Set(
    holdings.filter(({ priceSource }) => priceSource === 'TRADE').map(({ instrumentId }) => instrumentId),
  ).size

  const notices: Notice[] = [
    ...accounts
      .filter(({ importing }) => importing)
      .map(({ accountId, account }) => ({
        key: accountId,
        text: t('investments.importing', { account: account.displayName }),
      })),
    ...accounts
      .filter(({ missingOlderTransactions }) => missingOlderTransactions)
      .map(({ accountId, account }) => ({
        key: accountId,
        text: t('investments.missingOlder', { account: account.displayName }),
        links: [
          { to: `/investments/import?account=${accountId}`, text: t('investments.importOlder') },
          ...(linkWithout ? [{ to: linkWithout(accountId), text: t('investments.leaveOut') }] : []),
        ],
      })),
  ]
  if (withoutPrice.length > 0) {
    notices.push({ key: 'prices', text: t('investments.missingPrices', { names: withoutPrice.join(', ') }) })
  }
  if (fromTrades > 0) {
    notices.push({ key: 'trades', text: t('investments.pricesFromTrades', { count: fromTrades }) })
  }
  if (unconfirmed > 0) {
    notices.push({
      key: 'instruments',
      text: t('instruments.unconfirmed', { count: unconfirmed }),
      links: [{ to: `/investments/check${search}`, text: t('instruments.check') }],
    })
  }
  return <NoticeList notices={notices} />
}
