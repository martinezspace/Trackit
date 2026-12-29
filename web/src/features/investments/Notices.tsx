import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { useInstruments } from '@/api/instruments'
import { useAccountNotices } from '@/components/accountNotices'
import { NoticeList, type Notice } from '@/components/NoticeList'
import type { Portfolio } from '@/api/portfolio'
import { instrumentPage } from '@/lib/choices'
import type { AccountRow } from './rows'

type Props = {
  accounts: AccountRow[]
  /** The page without an account. Missing when only one is shown. */
  linkWithout?: (id: string) => string
  /** What's on an OKI and the user has to say whether it's tax-free there */
  undecided?: NonNullable<Portfolio['oki']>['undecided']
}

export const Notices = ({ accounts, linkWithout, undecided = [] }: Props) => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const toConfirm = (useInstruments().data ?? []).filter(({ confirmed }) => !confirmed)
  const unconfirmed = toConfirm.length

  const holdings = accounts.flatMap((account) => account.holdings)
  const withoutPrice = [...new Set(holdings.filter(({ price }) => price === null).map(({ name }) => name))]
  const fromTrades = new Set(
    holdings.filter(({ priceSource }) => priceSource === 'TRADE').map(({ instrumentId }) => instrumentId),
  ).size

  const notices: Notice[] = useAccountNotices(
    accounts.map((row) => ({ ...row, name: row.account.displayName })),
    linkWithout,
  )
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
  // The ones that aren't confirmed yet are asked about there
  for (const { instrumentId, name } of undecided) {
    if (toConfirm.some(({ id }) => id === instrumentId)) continue
    notices.push({
      key: `oki-${instrumentId}`,
      text: t('investments.okiUndecided', { name }),
      links: [{ to: `${instrumentPage(instrumentId)}/edit${search}`, text: t('investments.okiAnswer') }],
    })
  }
  return <NoticeList notices={notices} />
}
