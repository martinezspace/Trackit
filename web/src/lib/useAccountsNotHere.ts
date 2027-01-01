import { useEveryAccount } from '@/api/accounts'
import { useOtherAccounts, type OtherAccount } from '@/api/banking'
import { findBroker } from './brokers'

const plain = (name: string) => name.toLowerCase().replaceAll(/[^\p{L}\d]/gu, '')

/**
 * Accounts the user's money moves through that TrackOwn doesn't have. bank-account-service doesn't know about
 * investment accounts, so a broker's number is left out here when the user has an account at that broker.
 */
export const useAccountsNotHere = () => {
  const others = useOtherAccounts().data
  const investments = useEveryAccount()
  if (!others || investments.isPending) return undefined
  const brokers = (investments.data ?? []).flatMap(({ brokerName }) => {
    const payee = findBroker(brokerName)?.payee
    return payee ? [plain(brokerName), plain(payee)] : [plain(brokerName)]
  })
  const isHere = ({ kind, name, bank }: OtherAccount) =>
    kind === 'INVESTING' && [name, bank].some((each) => each && brokers.some((broker) => plain(each).includes(broker)))
  return others.filter((other) => !isHere(other))
}
