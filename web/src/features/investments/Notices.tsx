import { Info } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { isHeld, type AccountRow } from './rows'

type Props = {
  accounts: AccountRow[]
  /** The page without an account. Missing when only one is shown. */
  linkWithout?: (id: string) => string
}

/** Why some numbers are missing or only an estimate, and what to do about it. */
export const Notices = ({ accounts, linkWithout }: Props) => {
  const { t } = useTranslation()

  const holdings = accounts.flatMap((account) => account.holdings).filter(isHeld)
  const withoutPrice = [...new Set(holdings.filter(({ price }) => price === null).map(({ name }) => name))]
  const fromTrades = new Set(
    holdings.filter(({ priceSource }) => priceSource === 'TRADE').map(({ instrumentId }) => instrumentId),
  ).size

  const notices = [
    ...accounts
      .filter(({ importing }) => importing)
      .map(({ accountId, account }) => ({
        key: accountId,
        text: t('investments.importing', { account: account.displayName }),
        links: [],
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
    ...(withoutPrice.length > 0
      ? [{ key: 'prices', text: t('investments.missingPrices', { names: withoutPrice.join(', ') }), links: [] }]
      : []),
    ...(fromTrades > 0
      ? [{ key: 'trades', text: t('investments.pricesFromTrades', { count: fromTrades }), links: [] }]
      : []),
  ]
  if (notices.length === 0) return null

  return (
    <ul className="grid gap-2">
      {notices.map(({ key, text, links }) => (
        <li key={key} className="flex items-start gap-3 rounded-xl bg-card px-4 py-3 desktop:px-6">
          <Info className="mt-0.5 shrink-0 text-primary" size={18} aria-hidden />
          <p>
            {text}
            {links.map((link) => (
              <Link
                key={link.to}
                className="ml-2.5 font-semibold text-primary hover:underline"
                to={link.to}
                preventScrollReset
              >
                {link.text}
              </Link>
            ))}
          </p>
        </li>
      ))}
    </ul>
  )
}
