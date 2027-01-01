import type { ReactNode } from 'react'
import { useInView } from './hooks'

type Props = {
  /** In milliseconds, for a few next to each other */
  delay?: number
  className?: string
  children: ReactNode
}

/** Rises into its place the first time it's scrolled to */
export const Reveal = ({ delay = 0, className = '', children }: Props) => {
  const [ref, inView] = useInView<HTMLDivElement>()
  return (
    <div
      ref={ref}
      className={`transition-[translate,opacity] duration-700 ease-out ${inView ? '' : 'translate-y-5 opacity-0'} ${className}`}
      style={{ transitionDelay: `${delay}ms` }}
    >
      {children}
    </div>
  )
}
