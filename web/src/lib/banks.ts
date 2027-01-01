import { revolutMark, type Mark } from './marks'

/** Banks whose statement files TrackOwn can read. Which one a file is from is told by the file. */
export const banks: { name: string; letters: string; colour: string; symbol?: string; mark?: Mark }[] = [
  { name: 'Erste', letters: 'E', colour: 'bg-erste', symbol: 'EBS.VI' },
  { name: 'mBank', letters: 'm', colour: 'bg-mbank', symbol: 'MBK.WA' },
  { name: 'PKO', letters: 'PKO', colour: 'bg-pko', symbol: 'PKO.WA' },
  { name: 'ING', letters: 'ING', colour: 'bg-ing', symbol: 'INGA.AS' },
  { name: 'Millennium', letters: 'M', colour: 'bg-millennium', symbol: 'MIL.WA' },
  { name: 'Pekao', letters: 'P', colour: 'bg-pekao', symbol: 'PEO.WA' },
  { name: 'Alior', letters: 'A', colour: 'bg-alior', symbol: 'ALR.WA' },
  { name: 'Revolut', letters: 'R', colour: 'bg-revolut', mark: revolutMark },
]
