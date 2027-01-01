/** A text and what's selected in it */
export type Selected = { text: string; start: number; end: number }

/** Puts the marks around the selection, or where the cursor is, and keeps the words selected. */
export const wrap =
  (before: string, after = before, placeholder = '') =>
  ({ text, start, end }: Selected): Selected => {
    const chosen = text.slice(start, end) || placeholder
    return {
      text: text.slice(0, start) + before + chosen + after + text.slice(end),
      start: start + before.length,
      end: start + before.length + chosen.length,
    }
  }

/** Makes every selected line a point of a list. */
export const asList = ({ text, start, end }: Selected): Selected => {
  const from = text.lastIndexOf('\n', start - 1) + 1
  const lines = text
    .slice(from, end)
    .split('\n')
    .map((line) => (line.startsWith('- ') ? line : `- ${line}`))
    .join('\n')
  return { text: text.slice(0, from) + lines + text.slice(end), start: from + lines.length, end: from + lines.length }
}
