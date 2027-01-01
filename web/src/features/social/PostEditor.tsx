import { Bold, Eye, Italic, Link2, List } from 'lucide-react'
import { useId, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Markdown } from '@/components/Markdown'
import { Button } from '@/components/ui/button'
import { asList, wrap, type Selected } from './marks'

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
  const [previewing, setPreviewing] = useState(false)

  const tools = [
    { name: t('posts.bold'), Icon: Bold, change: wrap('**') },
    { name: t('posts.italic'), Icon: Italic, change: wrap('_') },
    { name: t('posts.list'), Icon: List, change: asList },
    { name: t('posts.link'), Icon: Link2, change: wrap('[', '](https://)', t('posts.linkText')) },
  ]

  const apply = (change: (selected: Selected) => Selected) => {
    const element = area.current
    if (!element) return
    const changed = change({ text: value, start: element.selectionStart, end: element.selectionEnd })
    onChange(changed.text)
    // The new text has to be in the field first
    requestAnimationFrame(() => {
      element.focus()
      element.setSelectionRange(changed.start, changed.end)
    })
  }

  return (
    <div className="grid gap-1.5">
      <div className="flex items-center justify-between gap-2">
        <label htmlFor={id} className="text-sm font-semibold">
          {t('posts.why')}
        </label>
        <div className="-mr-2.5 flex text-muted-foreground" role="toolbar" aria-label={t('posts.formatting')} aria-controls={id}>
          {tools.map(({ name, Icon, change }) => (
            <Button key={name} type="button" variant="ghost" size="icon" aria-label={name} disabled={previewing} onClick={() => apply(change)}>
              <Icon className="size-4.25" aria-hidden />
            </Button>
          ))}
          <Button
            type="button"
            variant="ghost"
            size="icon"
            aria-label={t('posts.preview')}
            aria-pressed={previewing}
            className="aria-pressed:text-primary"
            onClick={() => setPreviewing(!previewing)}
          >
            <Eye className="size-4.25" aria-hidden />
          </Button>
        </div>
      </div>
      {previewing ? (
        <div className="min-h-33 rounded-lg border border-input px-3.5 py-2.5">
          {value.trim() ? <Markdown text={value} /> : <p className="text-muted-foreground">{t('posts.nothingYet')}</p>}
        </div>
      ) : (
        <textarea
          ref={area}
          id={id}
          rows={5}
          maxLength={longest}
          value={value}
          onChange={(event) => onChange(event.target.value)}
          className="field-sizing-content min-h-33 w-full rounded-lg border border-input bg-transparent px-3.5 py-2.5"
        />
      )}
      {longest - value.length < 500 && (
        <p className="text-sm text-muted-foreground">{t('posts.left', { count: longest - value.length })}</p>
      )}
    </div>
  )
}
