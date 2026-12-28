import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { contact } from '@/lib/contact'
import { open } from '@/test/app'

const files = import.meta.glob<string>('./*.md', { eager: true, query: '?raw', import: 'default' })

test.each([
  ['/privacy', 'Privacy policy', 'Who is responsible', 'Polityka prywatności', 'Kto odpowiada za dane'],
  ['/terms', 'Terms of use', 'Who runs it', 'Regulamin', 'Kto go prowadzi'],
])('%s can be read in both languages, and says whom to write to', async (address, title, section, polishTitle, polishSection) => {
  open(address)
  expect(await screen.findByRole('heading', { level: 1, name: title })).toBeInTheDocument()
  expect((await screen.findByRole('heading', { level: 2, name: section })).parentElement).toHaveTextContent(contact.name)
  expect(document.body).not.toHaveTextContent('{')

  await userEvent.click(screen.getByRole('button', { name: 'PL' }))
  expect(await screen.findByRole('heading', { level: 1, name: polishTitle })).toBeInTheDocument()
  expect((await screen.findByRole('heading', { level: 2, name: polishSection })).parentElement).toHaveTextContent(contact.email)
  await userEvent.click(screen.getByRole('button', { name: 'EN' }))
  await waitFor(() => expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent(title))
})

test('both languages have the same sections', () => {
  const sections = (name: string) => files[`./${name}.md`]!.match(/^(## |- )/gm)
  expect(sections('privacy.pl')).toEqual(sections('privacy.en'))
  expect(sections('terms.pl')).toEqual(sections('terms.en'))
})
