import type { ComponentProps } from 'react'
import { Input } from '@/components/ui/input'

type Props = Omit<ComponentProps<'input'>, 'type' | 'value' | 'onChange'> & { value: string; onChange: (value: string) => void }

/** An amount of money, metres or percent above zero, with up to two decimal places. */
export const AmountInput = ({ value, onChange, ...input }: Props) => (
  <Input
    type="number"
    inputMode="decimal"
    min={0.01}
    max={10_000_000_000}
    step={0.01}
    value={value}
    onChange={(event) => onChange(event.target.value)}
    {...input}
  />
)
