/** Gives the browser a file to save, as if it had been a link to one. */
export const saveFile = (content: Blob, name: string) => {
  const address = URL.createObjectURL(content)
  const link = document.createElement('a')
  link.href = address
  link.download = name
  link.click()
  // Some browsers start reading it only after the click is over
  setTimeout(() => URL.revokeObjectURL(address), 60_000)
}
