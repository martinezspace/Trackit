import { useEffect, useState } from 'react'

/** The value once it stopped changing for a moment, for asking the backend about what's being typed */
export const useLater = <Value>(value: Value, ms = 350) => {
  const [settled, setSettled] = useState(value)
  useEffect(() => {
    const timer = setTimeout(() => setSettled(value), ms)
    return () => clearTimeout(timer)
  }, [value, ms])
  return settled
}
