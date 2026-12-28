import type { AccountType } from '@/api/accounts'
import type { ImportFormat } from '@/api/imports'

export type Broker = {
  /** Saved as the account's broker, so changing a name disconnects existing accounts from their import. */
  name: string
  letters: string
  colour: string
  format: ImportFormat
  /** File name endings, as the browser's file chooser wants them */
  files: string
  /** The kinds of account whose files TrackIt can read */
  types: AccountType[]
  /** What a bank calls it in a payment, when that isn't its name. Without numbers, as bank-account-service cleans them. */
  payee?: string
}

/** Brokers whose files TrackIt can read. */
export const brokers: Broker[] = [
  { name: 'Trading 212', letters: 'T', colour: 'bg-trading212', format: 'TRADING212_STANDARD', files: '.csv', types: ['BROKERAGE'], payee: 'Trading Markets' },
  { name: 'XTB', letters: 'X', colour: 'bg-xtb', format: 'XTB_STANDARD', files: '.xlsx,.xls', types: ['BROKERAGE', 'IKE', 'IKZE'] },
  { name: 'mBank', letters: 'm', colour: 'bg-mbank', format: 'MBANK_STANDARD', files: '.csv', types: ['BROKERAGE', 'IKE', 'IKZE'] },
  {
    name: 'Interactive Brokers',
    letters: 'IB',
    colour: 'bg-interactive-brokers',
    format: 'INTERACTIVE_BROKERS_STANDARD',
    files: '.csv',
    types: ['BROKERAGE'],
  },
  { name: 'Revolut', letters: 'R', colour: 'bg-revolut', format: 'REVOLUT_STANDARD', files: '.csv', types: ['BROKERAGE'] },
  { name: 'DEGIRO', letters: 'D', colour: 'bg-degiro', format: 'DEGIRO_STANDARD', files: '.csv', types: ['BROKERAGE'] },
  {
    name: 'Nationale-Nederlanden',
    letters: 'NN',
    colour: 'bg-nationale-nederlanden',
    format: 'NATIONALE_NEDERLANDEN_PPK',
    files: '.xlsx,.xls',
    types: ['PPK'],
  },
]

export const brokersFor = (type: AccountType) => brokers.filter(({ types }) => types.includes(type))

export const findBroker = (name: string): Broker | undefined => {
  return brokers.find((broker) => broker.name === name)
}
