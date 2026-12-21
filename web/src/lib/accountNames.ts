import type { TFunction } from 'i18next'
import type { AccountType } from '@/api/accounts'

type Named = { accountType: string; broker: string; accountName?: string | null }

/**
 * What followers call an investment account: the public name its owner gave it, else its kind and broker, as
 * "IKE · XTB". Never the owner's own name for it, which may say more than they want.
 */
export const publicNameOf = (t: TFunction, { accountType, broker, accountName }: Named) =>
  accountName || `${t(`accounts.type.${accountType as AccountType}`)} · ${broker}`
