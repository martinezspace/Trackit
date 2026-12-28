import { useState } from 'react'
import { elbstreamLogo } from '@/lib/elbstream'
import type { Mark } from '@/lib/marks'
import { Initials } from './Initials'

type Props = { letters: string; colour: string; symbol?: string; mark?: Mark; small?: boolean }

/**
 * A bank's or a broker's logo, or its initials when there is none. The name is always written next to it. Where one is
 * shown there has to be an ElbstreamCredit too, so the menu, which is on every page, has initials (BrokerLogo).
 */
export const CompanyLogo = ({ symbol, mark, small = false, ...initials }: Props) => {
  const [missing, setMissing] = useState(false)
  const size = small ? 'size-6.5 rounded-sm' : 'size-9 rounded-lg'
  if (mark)
    return (
      <svg className={`shrink-0 fill-current ${mark.colours} ${size}`} viewBox={mark.viewBox} aria-hidden>
        <path fillRule="evenodd" d={mark.path} />
      </svg>
    )
  if (!symbol || missing) return <Initials {...initials} small={small} />
  return (
    <img
      className={`shrink-0 object-cover ${size}`}
      src={elbstreamLogo(symbol)}
      alt=""
      loading="lazy"
      // Elbstream doesn't need to know which page it's on
      referrerPolicy="no-referrer"
      onError={() => setMissing(true)}
    />
  )
}
