import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Button } from './ui/button'

type Props = {
  /** Adds a button that leaves the window without saving */
  onCancel?: () => void
  /** What that button says instead of "Cancel" */
  cancel?: string
  children: ReactNode
}

/** The buttons at the bottom of a window or a side panel, under a line. The main one is the last. */
export const WindowActions = ({ onCancel, cancel, children }: Props) => {
  const { t } = useTranslation()
  return (
    <div className="-mx-4.5 mt-auto -mb-3 flex items-center justify-end gap-2.5 border-t px-4.5 pt-4 max-desktop:*:flex-2 desktop:-mx-6.5 desktop:-mb-2 desktop:px-6.5">
      {onCancel && (
        <Button className="max-desktop:flex-1!" variant="plain" onClick={onCancel}>
          {cancel ?? t('window.cancel')}
        </Button>
      )}
      {children}
    </div>
  )
}
