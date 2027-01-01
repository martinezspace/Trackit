import { useCallback, useState } from 'react'

/** How wide an element is, for what's placed in it by numbers. Give its ref to the element. */
export const useWidth = (otherwise: number) => {
  const [width, setWidth] = useState(otherwise)
  const ref = useCallback(
    (element: HTMLElement | null) => {
      if (!element) return undefined
      const measure = () => setWidth(element.clientWidth || otherwise)
      measure()
      const observer = new ResizeObserver(measure)
      observer.observe(element)
      return () => observer.disconnect()
    },
    [otherwise],
  )
  return { width, ref }
}
