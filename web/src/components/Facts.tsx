import type { ReactNode } from 'react'
import { InfoTip } from './InfoTip'

/** Names with their values, one per row. */
export const Facts = ({ children }: { children: ReactNode }) => <dl className="grid">{children}</dl>

type FactProps = {
  name: string
  /** What the number means, behind an "i" next to the name */
  hint?: string
  children: ReactNode
  /** A line above, where a new group starts */
  separate?: boolean
  className?: string
}

export const Fact = ({ name, hint, children, separate = false, className = '' }: FactProps) => (
  <div className={`flex justify-between gap-3.5 py-2 ${separate ? 'mt-2 border-t pt-3.25' : ''}`}>
    <dt className="text-muted-foreground">
      <span>{name}</span>
      {hint && <InfoTip name={name}>{hint}</InfoTip>}
    </dt>
    <dd className={`text-right font-semibold ${className}`}>{children}</dd>
  </div>
)
