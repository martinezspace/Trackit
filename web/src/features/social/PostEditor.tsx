import { Bold, Italic, Link2, List } from 'lucide-react'
import { useId, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Markdown } from '@/components/Markdown'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button } from '@/components/ui/button'

type Props = {
  value: string
  onChange: (value: string) => void
}

const longest = 5000

/**
 * Text with a little formatting, kept as Markdown. The buttons put the marks around what's selected, and Preview shows
 * it as readers will see it.
 */
export const PostEditor = ({ value, onChange }: Props) => {
  const { t } = useTranslation()
  const id = useId()
  const area = useRef<HTMLTextAreaElement>(null)
  const [view, setView] = useState<'write' | 'preview'>('write')

  // Wraps the selection, or puts the marks where the cursor is, and keeps the text selected
  const wrap = (before: string, after = before, placeholder = '') => {
    const element = area.current
    if (!element) return
    const { selectionStart: start, selectionEnd: end } = element
    const chosen = value.slice(start, end) || placeholder
    onChange(value.slice(0, start) + before + chosen + after + value.slice(end))
    requestAnimationFrame(() => {
      element.focus()
      element.setSelectionRange(start + before.length, start + before.length + chosen.length)
    })
  }

  const list = () => {
    const element = area.current
    if (!element) return
    const lineStart = value.lastIndexOf('\n', element.selectionStart - 1) + 1
    const end = element.selectionEnd
    const lines = value.slice(lineStart, end).split('\n').map((line) => (line.startsWith('- ') ? line : `- ${line}`))
    onChange(value.slice(0, lineStart) + lines.join('\n') + value.slice(end))
    requestAnimationFrame(() => element.focus())
  }

  return (
    <div className="grid gap-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <label htmlFor={id} className="text-sm font-semibold">
          {t('posts.why')}
        </label>
        <SegmentedControl
          label={t('posts.view')}
          options={[
            { value: 'write', text: t('posts.write') },
            { value: 'preview', text: t('posts.preview') },
          ]}
          value={view}
          onChange={setView}
        />
      </div>
      {view === 'write' ? (
        <>
          <div className="flex gap-1" role="toolbar" aria-label={t('posts.formatting')} aria-controls={id}>
            <Button type="button" variant="ghost" size="icon" aria-label={t('posts.bold')} onClick={() => wrap('**')}>
              <Bold aria-hidden />
            </Button>
            <Button type="button" variant="ghost" size="icon" aria-label={t('posts.italic')} onClick={() => wrap('_')}>
              <Italic aria-hidden />
            </Button>
            <Button type="button" variant="ghost" size="icon" aria-label={t('posts.list')} onClick={list}>
              <List aria-hidden />
            </Button>
            <Button
              type="button"
              variant="ghost"
              size="icon"
              aria-label={t('posts.link')}
              onClick={() => wrap('[', '](https://)', t('posts.linkText'))}
            >
              <Link2 aria-hidden />
            </Button>
          </div>
          <textarea
            ref={area}
            id={id}
            rows={6}
            maxLength={longest}
            value={value}
            onChange={(event) => onChange(event.target.value)}
            className="w-full rounded-lg border border-input bg-transparent px-3 py-2"
          />
          <p className="text-sm text-muted-foreground">{t('posts.left', { count: longest - value.length })}</p>
        </>
      ) : (
        <div className="min-h-32 rounded-lg border border-input px-3 py-2">
          {value.trim() ? <Markdown text={value} /> : <p className="text-muted-foreground">{t('posts.nothingYet')}</p>}
        </div>
      )}
    </div>
  )
}
