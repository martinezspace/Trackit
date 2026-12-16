import { expect, test } from 'vitest'
import en from './en.json'
import pl from './pl.json'

const keys = (texts: object, prefix = ''): string[] => {
  return Object.entries(texts).flatMap(([key, value]) =>
    typeof value === 'object' ? keys(value, `${prefix}${key}.`) : `${prefix}${key}`,
  )
}

// Polish has more plural forms than English, so their endings don't have to match
const withoutPlurals = (texts: object) =>
  [...new Set(keys(texts).map((key) => key.replace(/_(one|few|many|other)$/, '')))].sort()

test('both languages have the same texts', () => {
  expect(withoutPlurals(pl)).toEqual(withoutPlurals(en))
})
