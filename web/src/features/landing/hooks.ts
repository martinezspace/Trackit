import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { createFormat } from '@/lib/format'

/** Whether something was scrolled to */
export const useInView = <Shown extends Element>() => {
  const ref = useRef<Shown>(null)
  const [inView, setInView] = useState(false)
  useEffect(() => {
    if (!ref.current) return
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (!entry!.isIntersecting) return
        setInView(true)
        observer.disconnect()
      },
      { rootMargin: '0px 0px -10% 0px' },
    )
    observer.observe(ref.current)
    return () => observer.disconnect()
  }, [])
  return [ref, inView] as const
}

/** Made-up amounts are always shown: hiding them is for the user's own. */
export const useAmounts = () => createFormat(useTranslation().i18n.language, false)
