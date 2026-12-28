import type { ReactNode } from 'react'
import { useInView } from './hooks'

const away = {
  left: '-translate-x-12',
  right: 'translate-x-12',
  below: 'translate-y-10',
  above: '-translate-y-10',
  none: 'scale-90',
}

type SlideProps = { on: boolean; from?: keyof typeof away; delay?: number; className?: string; children: ReactNode }

/** Comes in from a side when it's on, and is away again when it isn't */
export const Slide = ({ on, from = 'below', delay = 0, className = '', children }: SlideProps) => (
  <div
    className={`transition-[translate,scale,opacity] duration-700 ease-[cubic-bezier(0.2,0.8,0.2,1)] ${on ? '' : `opacity-0 ${away[from]}`} ${className}`}
    style={{ transitionDelay: on ? `${delay}ms` : '0ms' }}
  >
    {children}
  </div>
)

/** Slides in the first time it's scrolled to */
export const Reveal = ({ children, ...slide }: Omit<SlideProps, 'on'>) => {
  const [ref, inView] = useInView<HTMLDivElement>()
  return (
    <div ref={ref}>
      <Slide on={inView} {...slide}>
        {children}
      </Slide>
    </div>
  )
}
