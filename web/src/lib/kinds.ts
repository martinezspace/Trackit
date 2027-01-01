import type { Portfolio } from '@/api/portfolio'

export type InstrumentKind = Portfolio['kinds'][number]['instrumentType']

/** Each kind keeps its colour, whatever else is held. Treasury bonds are bonds too, so they share one. */
export const kindColours: Record<InstrumentKind, string> = {
  ETF: 'var(--chart-1)',
  STOCK: 'var(--chart-2)',
  FUND: 'var(--chart-3)',
  BOND: 'var(--chart-4)',
  TREASURY_BOND: 'var(--chart-4)',
  OTHER: 'var(--chart-5)',
}
