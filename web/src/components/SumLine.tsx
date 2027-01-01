import type { ReactNode } from 'react'

type Props = {
  name: ReactNode
  /** The colour of its part in a bar or a circle. Its place stays empty without one. */
  colour?: string
  /** Without a dot, nor a place for it */
  plain?: boolean
  tone?: string
  children: ReactNode
}

/** A name and its number, one under another in a `<dl className="divide-y">`. */
export const SumLine = ({ name, colour, plain = false, tone = '', children }: Props) => (
  <div className="flex min-h-8 items-center gap-2.5">
    {!plain && <span className="size-2.25 shrink-0 rounded-full" style={{ background: colour }} aria-hidden />}
    <dt className="min-w-0">{name}</dt>
    <dd className={`ml-auto pl-3 text-right font-semibold ${tone}`}>{children}</dd>
  </div>
)
