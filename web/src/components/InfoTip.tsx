import { Info } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'

type Props = {
  /** What it explains, for screen readers */
  name: string
  children: ReactNode
}

/** A small "i" next to a name. Pointing at it or pressing it shows what the name means. */
export const InfoTip = ({ name, children }: Props) => {
  const { t } = useTranslation()
  return (
    <Popover>
      <PopoverTrigger
        openOnHover
        delay={100}
        // Small to look at, but 44 px to touch
        className="relative ml-1 inline-grid size-5 shrink-0 place-items-center rounded-full align-[-0.2em] text-muted-foreground transition-colors after:absolute after:-inset-3 hover:text-foreground"
        aria-label={t('info', { name })}
      >
        <Info size={15} aria-hidden />
      </PopoverTrigger>
      <PopoverContent className="w-80 leading-normal">{children}</PopoverContent>
    </Popover>
  )
}
