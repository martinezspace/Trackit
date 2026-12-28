import { useEffect, useRef, useState } from 'react'
import { wantsLessMotion } from '@/lib/motion'

/** Whether something is in view: `once` keeps saying yes after the first time. */
export const useInView = <Shown extends Element>({ margin = '0px 0px -15% 0px', once = true } = {}) => {
  const ref = useRef<Shown>(null)
  const [inView, setInView] = useState(false)
  useEffect(() => {
    if (!ref.current) return
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry!.isIntersecting) setInView(true)
        else if (!once) setInView(false)
        if (entry!.isIntersecting && once) observer.disconnect()
      },
      { rootMargin: margin },
    )
    observer.observe(ref.current)
    return () => observer.disconnect()
  }, [margin, once])
  return [ref, inView] as const
}

/** A number on its way from one amount to another, fast at first */
export const useCount = (from: number, to: number, on: boolean, delay = 0, duration = 1600) => {
  const [part, setPart] = useState(0)
  useEffect(() => {
    let frame: number
    const start = performance.now() + delay
    const step = (now: number) => {
      const done = on ? (wantsLessMotion() ? 1 : Math.min(1, Math.max(0, (now - start) / duration))) : 0
      setPart(1 - (1 - done) ** 3)
      if (on && done < 1) frame = requestAnimationFrame(step)
    }
    frame = requestAnimationFrame(step)
    return () => cancelAnimationFrame(frame)
  }, [on, delay, duration])
  return from + (to - from) * part
}
