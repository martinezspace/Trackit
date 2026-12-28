import { ArrowRight, Play } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { cn } from 'cn'
import { buttonVariants } from '@/components/ui/button'
import { demoAddress } from '@/lib/demo'

type Props = { size?: 'small' | 'wide' | 'big' }

const sizes = {
  small: '',
  wide: 'h-12 w-full text-base',
  big: 'h-15 px-8 text-xl motion-safe:animate-beckon',
}

/** Not a link inside the app, because the demo starts it again with its own data */
export const DemoLink = ({ size = 'big' }: Props) => {
  const { t } = useTranslation()
  return (
    <a className={cn(buttonVariants(), 'group', sizes[size])} href={demoAddress}>
      <Play className="fill-current" aria-hidden />
      {t('demo.see')}
      <ArrowRight className="transition-transform group-hover:translate-x-1" aria-hidden />
    </a>
  )
}
