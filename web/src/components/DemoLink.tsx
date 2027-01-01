import { ArrowRight } from 'lucide-react'
import { cn } from 'cn'
import { useTranslation } from 'react-i18next'
import { demoAddress } from '@/lib/demo'
import { buttonVariants } from './ui/button'

/** Not a link inside the app, because the demo starts it again with its own data */
export const DemoLink = ({ big = false }: { big?: boolean }) => {
  const { t } = useTranslation()
  return (
    <a className={cn(buttonVariants(), 'group', big && 'h-14 px-6.5 text-lg desktop:h-14')} href={demoAddress}>
      {t('demo.see')}
      <ArrowRight className="transition-transform group-hover:translate-x-1" aria-hidden />
    </a>
  )
}
