import { screen } from '@testing-library/react'

/** What a page says next to a name in one of its lists of numbers. The name can have an explanation after it. */
export const fact = (name: string) => screen.getAllByText(name, { selector: 'dt' })[0]!.nextElementSibling
