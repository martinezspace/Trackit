import type { ImportFormat } from '@/api/imports'

export type Broker = {
  /** Saved as the account's broker, so changing a name disconnects existing accounts from their import. */
  name: string
  letters: string
  colour: string
  format: ImportFormat
  /** File name endings, as the browser's file chooser wants them */
  files: string
  /** Set when the broker has only one kind of account */
  onlyType?: 'PPK'
}

/** Brokers whose files TrackIt can read. */
export const brokers: Broker[] = [
  { name: 'Trading 212', letters: 'T', colour: 'bg-trading212', format: 'TRADING212_STANDARD', files: '.csv' },
  { name: 'XTB', letters: 'X', colour: 'bg-xtb', format: 'XTB_STANDARD', files: '.xlsx,.xls' },
  {
    name: 'Nationale-Nederlanden',
    letters: 'NN',
    colour: 'bg-nationale-nederlanden',
    format: 'NATIONALE_NEDERLANDEN_PPK',
    files: '.xlsx,.xls',
    onlyType: 'PPK',
  },
]

export const findBroker = (name: string): Broker | undefined => {
  return brokers.find((broker) => broker.name === name)
}
