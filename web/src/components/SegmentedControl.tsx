import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group'

type Props<Value extends string> = {
  label: string
  options: { value: Value; text: string; count?: number }[]
  /** Nothing is chosen when it's missing */
  value?: Value
  onChange: (value: Value) => void
}

/** A few choices in one row, where one is chosen. On a phone the row scrolls when they don't all fit. */
export const SegmentedControl = <Value extends string>({ label, options, value, onChange }: Props<Value>) => {
  return (
    <ToggleGroup
      aria-label={label}
      className="max-w-full gap-0.5 bg-muted/60 p-[3px] max-desktop:overflow-x-auto"
      value={value === undefined ? [] : [value]}
      // Pressing the chosen one again would leave nothing chosen, so that does nothing
      onValueChange={([chosen]) => {
        const option = options.find((each) => each.value === chosen)
        if (option) onChange(option.value)
      }}
    >
      {options.map((option) => (
        <ToggleGroupItem
          key={option.value}
          value={option.value}
          className="h-11 min-w-8 shrink-0 rounded-md px-1.75 text-muted-foreground aria-pressed:bg-foreground aria-pressed:font-semibold aria-pressed:text-background desktop:h-8.5 desktop:min-w-9 desktop:px-3.25"
        >
          {option.text}
          {option.count !== undefined && <span className="font-normal opacity-65">{option.count}</span>}
        </ToggleGroupItem>
      ))}
    </ToggleGroup>
  )
}
