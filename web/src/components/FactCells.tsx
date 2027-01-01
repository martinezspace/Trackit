import type { ReactNode } from 'react'
import { InfoTip } from './InfoTip'

export type FactCell = {
  name: string
  /** What the number means, behind an "i" next to the name */
  hint?: string
  value: ReactNode
  /** Its colour, such as text-profit */
  tone?: string
  /** A quieter number beside it */
  note?: ReactNode
}

const columns: Record<number, string> = {
  1: '',
  2: 'grid-cols-2',
  3: 'grid-cols-3',
  4: 'grid-cols-2 beside:grid-cols-4',
  5: 'grid-cols-2 beside:grid-cols-5',
}

/** The few numbers under a chart or a title, in equal cells with lines between them. */
export const FactCells = ({ facts }: { facts: FactCell[] }) => (
  // Every cell draws its left and top line, and the row hides the ones at its edges
  <div className="overflow-hidden border-t border-t-faint">
    <dl className={`-mt-px -ml-px grid ${columns[facts.length] ?? columns[5]}`}>
      {facts.map(({ name, hint, value, tone = '', note }) => (
        <div
          key={name}
          className={`min-w-0 border-t border-l border-t-faint border-l-faint px-3 pt-3 pb-3.5 first:pl-4 desktop:first:pl-7 ${facts.length > 3 ? 'max-beside:odd:pl-4 desktop:px-5.5 desktop:max-beside:odd:pl-7' : 'desktop:pr-3 desktop:pl-7'}`}
        >
          <dt className="text-sm text-soft desktop:whitespace-nowrap">
            {name}
            {hint && <InfoTip name={name}>{hint}</InfoTip>}
          </dt>
          <dd className={`text-base font-semibold desktop:text-[1.2rem] ${tone}`}>
            {value}
            {note && (
              <span className="inline-block text-sm font-normal whitespace-nowrap text-soft max-desktop:block desktop:ml-2">
                {' '}
                {note}
              </span>
            )}
          </dd>
        </div>
      ))}
    </dl>
  </div>
)
