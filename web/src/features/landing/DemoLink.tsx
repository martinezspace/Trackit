import { ArrowRight } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { cn } from 'cn'
import { buttonVariants } from '@/components/ui/button'
import { demoAddress } from '@/lib/demo'

/** Not a link inside the app, because the demo starts it again with its own data */
export const DemoLink = () => {
  const { t } = useTranslation()
  return (
    <a className={cn(buttonVariants(), 'group h-13 px-6 text-lg')} href={demoAddress}>
      {t('demo.see')}
      <ArrowRight className="transition-transform group-hover:translate-x-1" aria-hidden />
    </a>
  )
}
