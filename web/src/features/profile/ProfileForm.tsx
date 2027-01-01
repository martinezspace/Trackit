import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useSaveProfile, type Profile } from '@/api/social'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { WindowActions } from '@/components/WindowActions'

type Props = {
  /** Missing when the profile is being made */
  profile?: Profile
  /** Given in a window, which is closed when it's saved or left */
  onDone?: () => void
}

/** Name, handle and a few words. The backend says when a handle is taken or can't be used. */
export const ProfileForm = ({ profile, onDone }: Props) => {
  const { t } = useTranslation()
  const save = useSaveProfile()
  const [displayName, setDisplayName] = useState(profile?.displayName ?? '')
  const [handle, setHandle] = useState(profile?.handle ?? '')
  const [bio, setBio] = useState(profile?.bio ?? '')

  const submit = (event: FormEvent) => {
    event.preventDefault()
    save.mutate({ displayName, handle, bio }, { onSuccess: () => onDone?.() })
  }

  const button = (
    <Button type="submit" className="justify-self-start" disabled={save.isPending}>
      {t(save.isPending ? 'profile.saving' : profile ? 'profile.save' : 'profile.make')}
    </Button>
  )

  return (
    <form className="grid gap-4" onSubmit={submit}>
      <div className="grid gap-4 desktop:grid-cols-2">
        <Field label={t('profile.name')}>
          {(ids) => <Input {...ids} value={displayName} maxLength={60} onChange={(event) => setDisplayName(event.target.value)} required />}
        </Field>
        <Field label={t('profile.handle')} hint={t('profile.handleHint')}>
          {(ids) => (
            <div className="relative">
              <span className="pointer-events-none absolute inset-y-0 left-3.5 flex items-center text-muted-foreground" aria-hidden>
                @
              </span>
              <Input
                {...ids}
                className="pl-8"
                value={handle}
                maxLength={31}
                autoCapitalize="none"
                autoCorrect="off"
                spellCheck={false}
                onChange={(event) => setHandle(event.target.value)}
                required
              />
            </div>
          )}
        </Field>
      </div>
      <Field label={t('profile.bio')} hint={t('profile.bioHint')}>
        {(ids) => (
          <textarea
            {...ids}
            rows={3}
            maxLength={300}
            value={bio}
            onChange={(event) => setBio(event.target.value)}
            className="w-full rounded-lg border border-input bg-transparent px-3.5 py-2.5"
          />
        )}
      </Field>
      <ErrorMessage error={save.error} />
      {onDone ? <WindowActions onCancel={onDone}>{button}</WindowActions> : button}
    </form>
  )
}
