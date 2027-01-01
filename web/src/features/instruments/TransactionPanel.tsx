import { useOutletContext, useParams } from 'react-router'
import type { InstrumentPosition } from '@/api/instruments'
import { SidePanel } from '@/components/SidePanel'
import { useCloseWindow } from '@/lib/useLeave'
import { findMerged, type Merged } from './sameDay'
import { TransactionDetails } from './TransactionDetails'

/** What the instrument's page gives to the windows over it. */
export type InstrumentContext = {
  position: InstrumentPosition
  transactions: Merged[]
  accountName: (id: string) => string
  linkBack: string
}

/** One transaction of the instrument, over its page. */
export const TransactionPanel = () => {
  const { transactionId } = useParams()
  const { position, transactions, accountName, linkBack } = useOutletContext<InstrumentContext>()
  const { close } = useCloseWindow(linkBack)

  const transaction = findMerged(transactions, transactionId)
  // For example when its account was just left out
  if (!transaction) return null

  return (
    <SidePanel onClose={close}>
      <TransactionDetails
        transaction={transaction}
        instrument={{ id: position.instrumentId, name: position.name }}
        accountName={accountName(transaction.accountId)}
      />
    </SidePanel>
  )
}
