import { ChevronRight, Landmark, TrendingUp } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { tile } from './ChoiceTile'
import { Window } from './Window'

const beginnings = [
  { name: 'investments', to: '/investments/accounts/new', Icon: TrendingUp },
  { name: 'bank', to: '/banking/connect', Icon: Landmark },
] as const

type Props = {
  text: string
  onClose: () => void
  /** What else can be done: `WindowActions` */
  children: ReactNode
}

/** The first thing someone new sees, with the two ways to begin */
export const Welcome = ({ text, onClose, children }: Props) => {
  const { t } = useTranslation()
  return (
    <Window title={t('introduction.title')} description={text} onClose={onClose}>
      <ul className="grid gap-2.5">
        {beginnings.map(({ name, to, Icon }) => (
          <li key={name}>
            <Link className={tile} to={to} onClick={onClose}>
              <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-secondary text-primary">
                <Icon size={19} aria-hidden />
              </span>
              <span className="min-w-0 flex-1">
                <span className="block font-semibold">{t(`introduction.begin.${name}`)}</span>
                <span className="block text-sm text-muted-foreground">{t(`introduction.begin.${name}Hint`)}</span>
              </span>
              <ChevronRight className="shrink-0 text-muted-foreground" size={18} aria-hidden />
            </Link>
          </li>
        ))}
      </ul>
      {children}
    </Window>
  )
}
