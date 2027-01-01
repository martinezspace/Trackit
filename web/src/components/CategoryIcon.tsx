import { createElement } from 'react'
import { iconOf } from '@/lib/categoryLook'

type Props = {
  code: string | null | undefined
  /** One of the user's own categories, which has no code */
  own?: boolean
}

/** The category's picture. One that's still missing stands out. */
export const CategoryIcon = ({ code, own = false }: Props) => (
  <span className={`grid w-6 shrink-0 place-items-center ${code || own ? 'text-muted-foreground' : 'text-primary'}`}>
    {createElement(iconOf(code, own), { size: 18, 'aria-hidden': true })}
  </span>
)
