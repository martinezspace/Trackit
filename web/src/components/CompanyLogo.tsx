import { useState } from 'react'
import { elbstreamLogo } from '@/lib/elbstream'
import { Initials } from './Initials'

type Props = { letters: string; colour: string; symbol?: string; mark?: string; small?: boolean }

/**
 * A bank's or a broker's logo, or its initials when there is none. The name is always written next to it. Where one is
 * shown there has to be an ElbstreamCredit too, so the menu, which is on every page, has initials (BrokerLogo).
 */
export const CompanyLogo = ({ symbol, mark, small = false, ...initials }: Props) => {
  const [missing, setMissing] = useState(false)
  const size = small ? 'size-6.5 rounded-sm' : 'size-9 rounded-lg'
  if (mark)
    return (
      <span className={`grid shrink-0 place-items-center bg-black text-white ${size}`} aria-hidden>
        <svg className="size-[62%] fill-current" viewBox="0 0 24 24">
          <path d={mark} />
        </svg>
      </span>
    )
  if (!symbol || missing) return <Initials {...initials} small={small} />
  return (
    <img
      className={`shrink-0 bg-white object-cover ${size}`}
      src={elbstreamLogo(symbol)}
      alt=""
      loading="lazy"
      // Elbstream doesn't need to know which page it's on
      referrerPolicy="no-referrer"
      onError={() => setMissing(true)}
    />
  )
}
