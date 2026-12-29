import { useEffect, useRef } from 'react'
import { Combobox, ComboboxContent, ComboboxInput, ComboboxItem, ComboboxList, ComboboxStatus } from '@/components/ui/combobox'

type Suggestion = { id: string; name: string; about?: string }

type Props<T extends Suggestion> = {
  id: string
  'aria-describedby'?: string
  value: T | null
  /** What fits the text, the likeliest first */
  suggestions: T[]
  /** Said in the list, when there's nothing to choose from */
  status: string | null
  /** For the next step of a choice, so that typing goes on without a click */
  isNext?: boolean
  /** For a narrow field on the right, whose list is wider */
  align?: 'start' | 'end'
  onType: (text: string) => void
  onChoose: (chosen: T | null) => void
}

/** A field that shows what can be chosen while it's typed in. Only one of those counts, not the text. */
export const SuggestionInput = <T extends Suggestion>({ value, suggestions, status, isNext, align, onType, onChoose, ...ids }: Props<T>) => {
  const input = useRef<HTMLInputElement>(null)
  useEffect(() => {
    if (isNext) input.current?.focus()
  }, [isNext])

  return (
    <Combobox
      items={suggestions}
      // They fit already
      filter={null}
      autoHighlight
      value={value}
      itemToStringLabel={(each: T) => each.name}
      isItemEqualToValue={(each: T, chosen: T) => each.id === chosen.id}
      onInputValueChange={(text) => onType(text)}
      onValueChange={onChoose}
    >
      <ComboboxInput
        {...ids}
        ref={input}
        autoComplete="off"
        maxLength={100}
        // Enter chooses here, and must not send the form around it
        onKeyDown={(event) => event.key === 'Enter' && event.preventDefault()}
      />
      <ComboboxContent align={align}>
        <ComboboxStatus>{suggestions.length === 0 ? status : null}</ComboboxStatus>
        <ComboboxList>
          {(each: T) => (
            <ComboboxItem key={each.id} value={each}>
              <span>{each.name}</span>
              {each.about && <span className="text-sm text-muted-foreground">{each.about}</span>}
            </ComboboxItem>
          )}
        </ComboboxList>
      </ComboboxContent>
    </Combobox>
  )
}
