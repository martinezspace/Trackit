import { FileSpreadsheet, Info } from 'lucide-react'
import { useRef, useState, type DragEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Hint } from '@/components/Hint'
import { Button } from '@/components/ui/button'

// The backends refuse anything larger (application.yml of investment-service and bank-account-service)
const maxBytes = 10 * 1024 * 1024

type Props = {
  hint: string
  /** Allowed file name endings, such as ".xlsx,.xls" */
  files: string
  sending: boolean
  onFile: (file: File) => void
}

export const FileDrop = ({ hint, files, sending, onFile }: Props) => {
  const { t } = useTranslation()
  const input = useRef<HTMLInputElement>(null)
  const [isOver, setIsOver] = useState(false)
  const [problem, setProblem] = useState<string>()
  const endings = files.split(',')

  const take = (file: File | undefined) => {
    if (!file || sending) return
    if (!endings.some((ending) => file.name.toLowerCase().endsWith(ending))) {
      setProblem(t('import.wrongFile', { files: endings.join(', ') }))
    } else if (file.size > maxBytes) {
      setProblem(t('import.tooBig'))
    } else {
      setProblem(undefined)
      onFile(file)
    }
  }

  const drop = (event: DragEvent) => {
    event.preventDefault()
    setIsOver(false)
    take(event.dataTransfer.files[0])
  }

  return (
    <div className="grid gap-4">
      <div
        className={`grid justify-items-center gap-2 rounded-xl border-[1.5px] border-dashed p-6 text-center transition-colors ${isOver ? 'border-primary bg-accent' : 'border-muted-foreground'}`}
        onDragOver={(event) => {
          event.preventDefault()
          setIsOver(true)
        }}
        onDragLeave={() => setIsOver(false)}
        onDrop={drop}
      >
        {/* Dropping files isn't possible on a phone */}
        <div className="hidden justify-items-center gap-2 desktop:grid">
          <FileSpreadsheet className="text-primary" size={30} strokeWidth={1.5} aria-hidden />
          <p className="text-lg font-semibold">{t('import.drop')}</p>
        </div>
        <p className="mb-1.5 text-sm text-muted-foreground">{t('import.kinds', { files: endings.join(', ') })}</p>
        <Button disabled={sending} onClick={() => input.current?.click()}>
          {t(sending ? 'import.uploading' : 'import.choose')}
        </Button>
        <input
          ref={input}
          type="file"
          accept={files}
          aria-label={t('import.choose')}
          hidden
          onChange={(event) => {
            take(event.target.files?.[0])
            // So that choosing the same file again counts as a change
            event.target.value = ''
          }}
        />
      </div>
      {problem && (
        <p className="font-medium text-destructive" role="alert">
          {problem}
        </p>
      )}
      <Hint icon={Info}>{hint}</Hint>
    </div>
  )
}
