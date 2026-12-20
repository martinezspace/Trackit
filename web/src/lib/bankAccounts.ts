import type { BankAccount } from '@/api/banking'

/** What the user calls it, or the bank's name for it. */
export const bankAccountName = ({ displayName, name }: Pick<BankAccount, 'displayName' | 'name'>) => displayName || name

/** Open accounts, which can be chosen, with cards last, because their balance usually isn't known. */
export const openInOrder = (accounts: BankAccount[]) =>
  accounts
    .filter(({ active }) => active)
    .toSorted(
      (a, b) =>
        Number(a.accountType === 'CREDIT') - Number(b.accountType === 'CREDIT') ||
        bankAccountName(a).localeCompare(bankAccountName(b)),
    )
