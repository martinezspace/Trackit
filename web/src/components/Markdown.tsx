import { Fragment, type ReactNode } from 'react'

/**
 * Shows the few kinds of Markdown a post can have: paragraphs, lists, **bold**, _italic_ and [links](https://…).
 * Everything else stays plain text. Other people wrote it, so it never becomes HTML: React escapes all of it, and a
 * link only opens http or https.
 */
export const Markdown = ({ text }: { text: string }) => (
  <div className="grid gap-2.5 break-words">
    {blocksOf(text).map((block, index) =>
      block.kind === 'paragraph' ? (
        <p key={index}>
          {block.lines.map((line, lineIndex) => (
            <Fragment key={lineIndex}>
              {lineIndex > 0 && <br />}
              {inline(line)}
            </Fragment>
          ))}
        </p>
      ) : block.kind === 'bullets' ? (
        <ul key={index} className="list-disc pl-5">
          {block.lines.map((line, lineIndex) => (
            <li key={lineIndex}>{inline(line)}</li>
          ))}
        </ul>
      ) : (
        <ol key={index} className="list-decimal pl-5">
          {block.lines.map((line, lineIndex) => (
            <li key={lineIndex}>{inline(line)}</li>
          ))}
        </ol>
      ),
    )}
  </div>
)

type Block = { kind: 'paragraph' | 'bullets' | 'numbers'; lines: string[] }

const bullet = /^\s*[-*]\s+/
const numbered = /^\s*\d+[.)]\s+/

const blocksOf = (text: string): Block[] => {
  const blocks: Block[] = []
  for (const line of text.replace(/\r\n?/g, '\n').split('\n')) {
    const kind = bullet.test(line) ? 'bullets' : numbered.test(line) ? 'numbers' : 'paragraph'
    const content = line.replace(kind === 'bullets' ? bullet : kind === 'numbers' ? numbered : /^/, '')
    const last = blocks.at(-1)
    if (!line.trim()) {
      if (last) blocks.push({ kind: 'paragraph', lines: [] })
    } else if (last && last.kind === kind && (kind !== 'paragraph' || last.lines.length)) {
      last.lines.push(content)
    } else if (last && kind === 'paragraph' && last.kind === 'paragraph') {
      last.lines.push(content)
    } else {
      blocks.push({ kind, lines: [content] })
    }
  }
  return blocks.filter(({ lines }) => lines.length)
}

// A link, bold, then italic. The first that starts earliest wins, and what's inside is read again.
const patterns: [RegExp, (match: RegExpExecArray, key: number) => ReactNode][] = [
  [
    /\[([^\]]+)\]\((https?:\/\/[^\s)]+)\)/,
    (match, key) => (
      <a key={key} href={match[2]} target="_blank" rel="noopener noreferrer nofollow" className="text-primary underline">
        {inline(match[1]!)}
      </a>
    ),
  ],
  [/\*\*([^*]+)\*\*/, (match, key) => <strong key={key}>{inline(match[1]!)}</strong>],
  [/(?:^|(?<=\W))[_*]([^_*]+)[_*](?=\W|$)/, (match, key) => <em key={key}>{inline(match[1]!)}</em>],
]

const inline = (text: string): ReactNode[] => {
  const parts: ReactNode[] = []
  let rest = text
  while (rest) {
    const found = patterns
      .map(([pattern, render]) => ({ match: pattern.exec(rest), render }))
      .filter((each): each is { match: RegExpExecArray; render: (typeof patterns)[number][1] } => each.match !== null)
      .sort((a, b) => a.match.index - b.match.index)[0]
    if (!found) {
      parts.push(rest)
      break
    }
    if (found.match.index > 0) parts.push(rest.slice(0, found.match.index))
    parts.push(found.render(found.match, parts.length))
    rest = rest.slice(found.match.index + found.match[0].length)
  }
  return parts
}
