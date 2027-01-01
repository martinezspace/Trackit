import { useTranslation } from 'react-i18next'
import { useNavigate, useOutletContext } from 'react-router'
import { useInstruments } from '@/api/instruments'
import { QueryState } from '@/components/QueryState'
import { Window } from '@/components/Window'
import { instrumentPage } from '@/lib/choices'
import { useCloseWindow } from '@/lib/useLeave'
import { InstrumentForm } from './InstrumentForm'
import type { InstrumentContext } from './TransactionPanel'

/** Says what the instrument on the page is. */
export const InstrumentWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const instruments = useInstruments()
  const { position, linkBack } = useOutletContext<InstrumentContext>()

  const { close } = useCloseWindow(linkBack)

  return (
    <Window title={t('instruments.editTitle')} description={t('instruments.onlyYou')} onClose={close}>
      <QueryState query={instruments}>
        {(all) => {
          const instrument = all.find(({ id }) => id === position.instrumentId)
          if (!instrument) return null
          return (
            <InstrumentForm
              key={instrument.id}
              instrument={instrument}
              all={all}
              onSkip={close}
              onSaved={(id) => (id === instrument.id ? close() : navigate(instrumentPage(id), { replace: true }))}
            />
          )
        }}
      </QueryState>
    </Window>
  )
}
