import { createContext, useContext } from 'react'

/** The left side of the bar on top of a phone, where a page puts the way back. Null on bigger screens. */
export const PhoneTop = createContext<HTMLElement | null>(null)

export const usePhoneTop = () => useContext(PhoneTop)
