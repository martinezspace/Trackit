import { useTranslation } from 'react-i18next'
import { Switch } from '@/components/Switch'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { panelNames, panels, type PanelName } from './panels'

/** Which panels Home shows. Each switch counts right away. */
export const EditHome = ({ onClose }: { onClose: () => void }) => {
  const { t } = useTranslation()
  return (
    <Window title={t('home.edit')} description={t('home.editHint')} onClose={onClose}>
      <ul className="divide-y">
        {panelNames.map((name) => (
          <PanelSwitch key={name} name={name} />
        ))}
      </ul>
      <WindowActions>
        <Button onClick={onClose}>{t('home.editDone')}</Button>
      </WindowActions>
    </Window>
  )
}

const PanelSwitch = ({ name }: { name: PanelName }) => {
  const { t } = useTranslation()
  const { use: useShown, set } = panels[name]
  const shown = useShown()
  return (
    <li className="flex min-h-14 items-center gap-4 py-2">
      <div className="grid min-w-0 flex-1">
        <p className="font-medium">{t(`home.panels.${name}`)}</p>
        <p className="text-sm text-muted-foreground">{t(`home.panelsAbout.${name}`)}</p>
      </div>
      <Switch label={t(`home.panels.${name}`)} checked={shown} onChange={set} />
    </li>
  )
}
