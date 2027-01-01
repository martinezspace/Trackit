import { useTranslation } from 'react-i18next'
import { SegmentedControl } from './SegmentedControl'

type Props = {
  isHousehold: boolean
  onChange: (view: 'me' | 'household') => void
  /** Where there's only room for a short name */
  short: boolean
}

/** The user's own money, or what they and their partner share: one switch for the whole app. */
export const ViewSwitch = ({ isHousehold, onChange, short }: Props) => {
  const { t } = useTranslation()
  return (
    <div data-tour="household">
      <SegmentedControl
        className={short ? 'gap-3.5 wide:gap-4.5' : ''}
        label={t('household.view')}
        options={[
          { value: 'me', text: t('household.me') },
          { value: 'household', text: t('household.title'), short: short ? t('household.us') : undefined },
        ]}
        value={isHousehold ? 'household' : 'me'}
        onChange={onChange}
      />
    </div>
  )
}
