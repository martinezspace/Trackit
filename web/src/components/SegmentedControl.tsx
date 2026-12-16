import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group'

type Props<Value extends string> = {
  label: string
  options: { value: Value; text: string }[]
  value: Value
  onChange: (value: Value) => void
}

/** A few choices in one row, where exactly one is chosen. */
export const SegmentedControl = <Value extends string>({ label, options, value, onChange }: Props<Value>) => {
  return (
    <ToggleGroup
      aria-label={label}
      className="gap-0.5 bg-muted/60 p-[3px]"
      value={[value]}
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
          className="h-11 rounded-md px-3.25 text-muted-foreground aria-pressed:bg-foreground aria-pressed:font-semibold aria-pressed:text-background desktop:h-8.5"
        >
          {option.text}
        </ToggleGroupItem>
      ))}
    </ToggleGroup>
  )
}
