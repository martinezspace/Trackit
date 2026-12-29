import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { format, parseISO } from 'date-fns'

/** Chooses a day (yyyy-MM-dd) in the calendar of a date field. */
export const chooseDay = async (field: HTMLElement, day: string) => {
  const date = parseISO(day)
  await userEvent.click(field)
  await userEvent.selectOptions(await screen.findByRole('combobox', { name: /year/i }), format(date, 'yyyy'))
  await userEvent.selectOptions(screen.getByRole('combobox', { name: /month/i }), format(date, 'MMM'))
  await userEvent.click(screen.getByRole('button', { name: new RegExp(` ${format(date, 'd MMMM yyyy')}`) }))
}
