import { useState } from 'react'
import { Wallet } from 'lucide-react'
import { instrumentLogo, useInstruments } from '@/api/instruments'

type Props = { id: string; name: string; colour?: string; size?: 'small' | 'normal' | 'large' }

const sizes = {
  small: 'size-6.5 rounded-sm border text-[0.65rem]',
  normal: 'size-9 rounded-lg border-2 text-sm',
  large: 'size-13.5 rounded-xl border-2 text-2xl',
}

/**
 * The company's logo, or its first letter when there is none. The colour is the one it has in the circle chart.
 * Someone else's instrument, as on a post, is found through investment-service. A page with logos has to end with a
 * LogoCredit.
 */
export const InstrumentTile = ({ id, name, colour, size = 'normal' }: Props) => {
  const instruments = useInstruments()
  const [missing, setMissing] = useState<string>()
  const own = instruments.data?.find((each) => each.id === id)
  const logoUrl = own ? (own.logoUrl ?? undefined) : instruments.data ? instrumentLogo(id) : undefined
  const hasLogo = logoUrl !== undefined && logoUrl !== missing

  return (
    <span
      className={`grid shrink-0 place-items-center overflow-hidden border-transparent font-semibold ${sizes[size]} ${hasLogo ? '' : 'bg-secondary text-secondary-foreground'}`}
      style={{ borderColor: colour }}
      aria-hidden
    >
      {hasLogo ? (
        <img
          className={`size-full object-cover ${size === 'large' ? 'rounded-[10px]' : 'rounded-[5px]'}`}
          src={logoUrl}
          alt=""
          // Elbstream doesn't need to know which page it's on
          referrerPolicy="no-referrer"
          onError={() => setMissing(logoUrl)}
        />
      ) : (
        name.charAt(0).toUpperCase()
      )}
    </span>
  )
}

/** Stands in for a logo next to the cash */
export const CashTile = ({ colour, size = 'normal' }: Pick<Props, 'colour' | 'size'>) => (
  <span
    className={`grid shrink-0 place-items-center border-transparent bg-secondary text-secondary-foreground ${sizes[size]}`}
    style={{ borderColor: colour }}
    aria-hidden
  >
    <Wallet className={size === 'small' ? 'size-3.5' : size === 'large' ? 'size-6' : 'size-4.5'} />
  </span>
)
