import { useState } from 'react'
import { logoAddress, useInstruments } from '@/api/instruments'

type Props = { id: string; name: string; colour?: string; size?: 'small' | 'normal' | 'large' }

const sizes = {
  small: 'size-6.5 rounded-sm border text-[0.65rem]',
  normal: 'size-9 rounded-lg border-2 text-sm',
  large: 'size-13.5 rounded-xl border-2 text-2xl',
}

/** The company's logo, or its first letter when there is none. The colour is the one it has in the circle chart. */
export const InstrumentTile = ({ id, name, colour, size = 'normal' }: Props) => {
  const instruments = useInstruments()
  const [broken, setBroken] = useState(false)
  const hasLogo = !broken && instruments.data?.some((each) => each.id === id && each.hasLogo)

  return (
    <span
      // Logos are made for a white background, and some can't be seen on a dark one
      className={`grid shrink-0 place-items-center overflow-hidden border-transparent font-semibold ${sizes[size]} ${hasLogo ? 'bg-white' : 'bg-secondary text-secondary-foreground'}`}
      style={{ borderColor: colour }}
      aria-hidden
    >
      {hasLogo ? (
        <img className="size-full object-contain" src={logoAddress(id)} alt="" onError={() => setBroken(true)} />
      ) : (
        name.charAt(0).toUpperCase()
      )}
    </span>
  )
}
