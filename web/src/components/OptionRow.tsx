import type { ReactNode } from 'react'

type Props = {
  icon?: ReactNode
  name: ReactNode
  hint?: ReactNode
  /** The switch, select or button at the end */
  children: ReactNode
  /** Not in a list, but by itself */
  alone?: boolean
}

/** One setting: its name with a few words about it, and what changes it. Put it in a `<ul className="divide-y">`. */
export const OptionRow = ({ icon, name, hint, children, alone = false }: Props) => {
  const Row = alone ? 'div' : 'li'
  return (
    <Row className="flex min-h-15.5 items-center gap-3 py-2 max-desktop:has-[select]:flex-wrap">
      {icon}
      <div className="grid min-w-0 flex-1 leading-snug max-desktop:has-[+[data-slot=native-select-wrapper]]:basis-50">
        <span className="font-semibold break-words">{name}</span>
        {hint && <span className="text-sm break-words text-muted-foreground">{hint}</span>}
      </div>
      {children}
    </Row>
  )
}
