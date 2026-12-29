import { useTranslation } from 'react-i18next'
import type { AccountType } from '@/api/accounts'
import type { BondOffer } from '@/api/bonds'
import { useFormat } from './format'

/**
 * The broker of an account with treasury bonds, whose bonds are added by hand. investment-service knows such an account
 * by it too (InvestmentAccount.BONDS), so it's never translated or changed.
 */
export const bondsBroker = { name: 'Obligacje skarbowe', letters: 'OS', colour: 'bg-treasury-bonds' }

/** The kinds of account bonds can be on, at PKO BP and Pekao */
export const bondAccountTypes: AccountType[] = ['BROKERAGE', 'IKE', 'IKZE', 'OKI']

export const holdsBonds = ({ brokerName }: { brokerName: string }) => brokerName === bondsBroker.name

/** 5.35%, or "not known yet" */
export const useRateText = () => {
  const { t } = useTranslation()
  const format = useFormat()
  return (pct: string | null) => (pct === null ? t('bonds.rateUnknown') : `${format.rate(pct)}%`)
}

/** What the interest follows after the first period, such as "inflation + 2%". */
export const useLaterRateText = () => {
  const { t } = useTranslation()
  const format = useFormat()
  return ({ basedOn, marginPct }: Pick<BondOffer, 'basedOn' | 'marginPct'>) => {
    const base = t(`bonds.basedOn.${basedOn}`)
    return marginPct !== null && Number(marginPct) > 0 ? `${base} + ${format.rate(marginPct)}%` : base
  }
}
