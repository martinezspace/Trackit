import type { ReactNode } from 'react'
import { Window } from './Window'

type Props = { title: string; text: string; onClose: () => void; children: ReactNode }

/** The first thing someone new sees, with what they can do now */
export const Welcome = ({ title, text, onClose, children }: Props) => (
  <Window title={title} onClose={onClose}>
    <div className="-mx-5 -mt-1 h-28 overflow-hidden bg-(image:--sky) desktop:-mx-7" aria-hidden>
      <svg className="h-full w-full" viewBox="0 0 540 112" preserveAspectRatio="xMidYMax slice">
        <circle className="fill-blue" cx="428" cy="34" r="11" />
        <path className="fill-primary/25" d="M0 112V92l70-30 44 20 78-44 60 34 84-50 70 36 62-22 72 30v46Z" />
        <path className="fill-primary" d="M0 112V104l96-26 52 14 84-40 46 24 98-54 58 38 44-14 62 26v40Z" />
      </svg>
    </div>
    <p>{text}</p>
    <div className="mt-1 flex flex-wrap gap-2 max-desktop:*:w-full">{children}</div>
  </Window>
)
