import type { ReactNode } from 'react'

/** Which line it is. The dot is for a mark on a line, such as a purchase. */
export type LineKind = 'main' | 'second' | 'dot'

const samples: Record<LineKind, string> = {
  main: 'h-0.5 w-4 bg-primary',
  second: 'h-[1.5px] w-4 bg-soft',
  dot: 'size-2.5 rounded-full border-2 border-primary',
}

const Sample = ({ kind, colour }: { kind?: LineKind; colour?: string }) => (
  <span className="grid w-4 shrink-0 place-items-center" aria-hidden>
    {kind && <span className={`block ${samples[kind]}`} style={kind === 'dot' ? { borderColor: colour } : undefined} />}
  </span>
)

export type ChartKey = {
  kind: LineKind
  text: string
  /** Of a dot. The main colour without one. */
  colour?: string
}

/** What each line of a chart is */
export const ChartKeys = ({ keys }: { keys: ChartKey[] }) => (
  <ul className="flex flex-wrap gap-x-4.5 gap-y-1 text-sm text-soft">
    {keys.map(({ kind, text, colour }) => (
      <li key={text} className="flex items-center gap-2 whitespace-nowrap">
        <Sample kind={kind} colour={colour} />
        {text}
      </li>
    ))}
  </ul>
)

type FactProps = { name: string; kind?: LineKind; tone?: string; children: ReactNode }

/** One number of the day under the mouse */
export const ChartFact = ({ name, kind, tone = '', children }: FactProps) => (
  <div className="flex items-center gap-2.5">
    <Sample kind={kind} />
    <dt className="text-muted-foreground">{name}</dt>
    <dd className={`ml-auto pl-5 font-semibold ${tone}`}>{children}</dd>
  </div>
)
