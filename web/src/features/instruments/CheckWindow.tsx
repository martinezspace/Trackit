import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { useInstruments, type Instrument } from '@/api/instruments'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { InstrumentForm } from './InstrumentForm'

/** Goes through all instruments that aren't confirmed yet, one after another. */
export const CheckWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const instruments = useInstruments()
  const close = () => navigate(`/investments${search}`, { replace: true, preventScrollReset: true })

  return (
    <Window title={t('instruments.checkTitle')} description={t('instruments.onlyYou')} onClose={close}>
      <QueryState query={instruments}>{(all) => <Queue instruments={all} onDone={close} />}</QueryState>
    </Window>
  )
}

const Queue = ({ instruments, onDone }: { instruments: Instrument[]; onDone: () => void }) => {
  const { t } = useTranslation()
  const [skipped, setSkipped] = useState<string[]>([])
  // These can still be in the list as unconfirmed, until it's loaded again
  const [saved, setSaved] = useState<string[]>([])
  const left = instruments.filter(({ id, confirmed }) => !confirmed && !skipped.includes(id) && !saved.includes(id))
  const next = left[0]

  if (!next) {
    return (
      <div className="grid gap-5">
        <p>{t('instruments.allChecked')}</p>
        <WindowActions>
          <Button onClick={onDone}>{t('instruments.close')}</Button>
        </WindowActions>
      </div>
    )
  }

  return (
    <div className="grid gap-5">
      <p className="text-sm text-muted-foreground" aria-live="polite">
        {t('instruments.left', { count: left.length })}
      </p>
      <InstrumentForm
        key={next.id}
        instrument={next}
        all={instruments}
        compared={saved}
        onSaved={(id) => setSaved([...saved, next.id, id])}
        onSkip={() => setSkipped([...skipped, next.id])}
        skip={t('instruments.skip')}
      />
    </div>
  )
}
