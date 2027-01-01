import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group'

type Props<Value extends string> = {
  label: string
  /** `short` is shown instead of the text where there's little room */
  options: { value: Value; text: string; short?: string; count?: number }[]
  /** Nothing is chosen when it's missing */
  value?: Value
  onChange: (value: Value) => void
  className?: string
}

/** A few choices in one row, where the chosen one is underlined. The row scrolls when they don't all fit. */
export const SegmentedControl = <Value extends string>({ label, options, value, onChange, className = '' }: Props<Value>) => {
  return (
    <ToggleGroup
      aria-label={label}
      className={`max-w-full gap-4.5 overflow-x-auto rounded-none [scrollbar-width:none] ${className}`}
      value={value === undefined ? [] : [value]}
      // Pressing the chosen one again would leave nothing chosen, so that does nothing
      onValueChange={([chosen]) => {
        const option = options.find((each) => each.value === chosen)
        if (option) onChange(option.value)
      }}
    >
      {options.map(({ value: each, text, short, count }) => (
        <ToggleGroupItem
          key={each}
          value={each}
          aria-label={short ? text : undefined}
          className="group relative h-11 min-w-0 shrink-0 rounded-none px-0 text-base font-normal text-soft underline-chosen hover:bg-transparent hover:text-foreground aria-pressed:bg-transparent aria-pressed:font-semibold aria-pressed:text-foreground desktop:h-8.5"
        >
          <span className="steady" data-text={short ?? text}>
            {short ?? text}
          </span>
          {count !== undefined && <span className="font-normal text-muted-foreground">{count}</span>}
        </ToggleGroupItem>
      ))}
    </ToggleGroup>
  )
}
