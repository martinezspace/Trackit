import { useTranslation } from 'react-i18next'
import { useHouseholdView } from '@/lib/household'
import { SegmentedControl } from './SegmentedControl'

/** The user's own money, or what they and their partner share. Nothing without a partner. */
export const ViewSwitch = ({ className }: { className?: string }) => {
  const { t } = useTranslation()
  const { partner, isHousehold, show } = useHouseholdView()
  if (!partner) return null
  return (
    <div className={className}>
      <div className="w-fit" data-tour="household">
        <SegmentedControl
          label={t('household.view')}
          options={[
            { value: 'me', text: t('household.me') },
            { value: 'household', text: t('household.title') },
          ]}
          value={isHousehold ? 'household' : 'me'}
          onChange={show}
        />
      </div>
    </div>
  )
}
