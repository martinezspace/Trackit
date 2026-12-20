import { createElement } from 'react'
import { colourOf, iconOf } from './categories'

type Props = {
  code: string | null | undefined
  /** One of the user's own categories, which has no code */
  own?: boolean
}

/** The category's picture on a square of its colour. */
export const CategoryIcon = ({ code, own = false }: Props) => (
  <span
    className="grid size-9 shrink-0 place-items-center rounded-lg"
    style={{ background: `color-mix(in oklab, ${colourOf(code)} 28%, transparent)` }}
  >
    {createElement(iconOf(code, own), { size: 18, 'aria-hidden': true })}
  </span>
)
