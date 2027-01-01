import { createElement, type ReactNode } from 'react'
import type { LucideIcon } from 'lucide-react'

type Props = { icon: LucideIcon; title?: string; children: ReactNode }

/** Something worth knowing in a window, in a quiet box of its own. */
export const Hint = ({ icon, title, children }: Props) => (
  <div className="flex gap-3.5 rounded-xl bg-secondary px-4 py-3 text-sm text-soft">
    {createElement(icon, { size: 18, className: 'mt-0.5 shrink-0', 'aria-hidden': true })}
    <div className="grid min-w-0 gap-0.5">
      {title && <p className="text-base leading-snug font-semibold text-foreground">{title}</p>}
      <p>{children}</p>
    </div>
  </div>
)
