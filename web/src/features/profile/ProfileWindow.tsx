import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { useProfile } from '@/api/social'
import { QueryState } from '@/components/QueryState'
import { Window } from '@/components/Window'
import { useCloseWindow } from '@/lib/useLeave'
import { ProfileForm } from './ProfileForm'

/** Changing the name, handle or the few words about yourself */
export const ProfileWindow = () => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const profile = useProfile()
  const { close } = useCloseWindow({ pathname: '/profile', search })

  return (
    <Window title={t('profile.edit')} onClose={close}>
      <QueryState query={profile}>{(found) => <ProfileForm profile={found ?? undefined} onDone={close} />}</QueryState>
    </Window>
  )
}
