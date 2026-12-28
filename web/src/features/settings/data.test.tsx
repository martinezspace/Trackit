import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { saveFile } from '@/lib/saveFile'
import { open } from '@/test/app'
import { backend } from '@/test/backend'

vi.mock('@/lib/saveFile', () => ({ saveFile: vi.fn<(content: Blob, name: string) => void>() }))

const openWindow = async () => {
  open('/settings/data')
  const panel = await screen.findByRole('region', { name: 'Your data' })
  await userEvent.click(within(panel).getByRole('link', { name: 'Delete…' }))
  return within(await screen.findByRole('dialog', { name: 'Delete everything for good?' }))
}

test('everything can be downloaded as one file with the day in its name', async () => {
  open('/settings/data')
  await userEvent.click(await screen.findByRole('button', { name: 'Download' }))

  await waitFor(() => expect(saveFile).toHaveBeenCalledOnce())
  const [content, name] = vi.mocked(saveFile).mock.lastCall!
  expect(await content.text()).toBe('a zip file')
  expect(name).toMatch(/^trackit-\d{4}-\d{2}-\d{2}\.zip$/)
})

test('a download that fails says why and saves nothing', async () => {
  vi.mocked(saveFile).mockClear()
  backend.myDataRefused = { status: 502, detail: "Your data can't be collected right now. Try again in a moment." }
  open('/settings/data')
  await userEvent.click(await screen.findByRole('button', { name: 'Download' }))

  expect(await screen.findByRole('alert')).toHaveTextContent("Your data can't be collected right now")
  expect(saveFile).not.toHaveBeenCalled()
})

test('everything is deleted only after typing the word', async () => {
  const dialog = await openWindow()
  const confirm = dialog.getByRole('button', { name: 'Delete everything' })
  expect(confirm).toBeDisabled()
  await userEvent.type(dialog.getByRole('textbox', { name: 'Type DELETE to confirm' }), 'delet')
  expect(confirm).toBeDisabled()
  expect(backend.deletedEverything).toBe(0)

  await userEvent.type(dialog.getByRole('textbox'), 'e')
  await userEvent.click(confirm)

  expect(await screen.findByText('Everything was deleted.')).toBeInTheDocument()
  expect(screen.getByRole('heading', { name: /Dashboard/, level: 1 })).toBeInTheDocument()
  expect(backend.deletedEverything).toBe(1)
})

test('when deleting is refused, the window stays and says why', async () => {
  backend.myDataRefused = { status: 400, detail: 'An import is still running. Wait for it or stop it first.' }
  const dialog = await openWindow()
  await userEvent.type(dialog.getByRole('textbox'), 'DELETE')
  await userEvent.click(dialog.getByRole('button', { name: 'Delete everything' }))

  expect(await dialog.findByRole('alert')).toHaveTextContent('An import is still running')
  expect(dialog.getByRole('button', { name: 'Delete everything' })).toBeEnabled()
})
