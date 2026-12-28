import { Landmark } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { ApiError } from '@/api/client'
import { useBanks, useConnectBank, type Bank } from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { QueryState } from '@/components/QueryState'
import { Window } from '@/components/Window'
import { Button } from '@/components/ui/button'

/** Choosing a bank, saying what TrackIt will read, and going there to approve. */
export const ConnectWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const banks = useBanks()

  return (
    <Window title={t('banking.connectTitle')} description={t('banking.connectIntro')} onClose={() => navigate('/banking')}>
      {isNotOpen(banks.error) ? <NotOpenYet /> : <QueryState query={banks}>{(loaded) => <ChooseBank banks={loaded} />}</QueryState>}
    </Window>
  )
}

// Enable Banking gives TrackIt only accounts linked there by hand, so for now connecting is for few people
const isNotOpen = (error: Error | null) => error instanceof ApiError && error.status === 403

const NotOpenYet = () => {
  const { t } = useTranslation()
  return (
    <div className="grid gap-4">
      <p>{t('banking.notOpenYet')}</p>
      <ButtonLink className="justify-self-end" to="/banking/import">
        {t('banking.import')}
      </ButtonLink>
    </div>
  )
}

const ChooseBank = ({ banks }: { banks: Bank[] }) => {
  const { t } = useTranslation()
  const connect = useConnectBank()
  const [chosen, setChosen] = useState<string>()
  // Going to the bank takes a moment after the answer comes
  const leaving = connect.isPending || connect.isSuccess

  return (
    <div className="grid gap-5">
      <fieldset disabled={leaving}>
        <legend className="mb-2 text-sm font-semibold">{t('banking.whichBank')}</legend>
        <div className="grid gap-2.5 desktop:grid-cols-2">
          {banks.map((bank) => (
            <ChoiceTile
              key={bank.name}
              name="bank"
              icon={<BankLogo bank={bank} />}
              title={bank.name}
              checked={bank.name === chosen}
              onChange={() => setChosen(bank.name)}
            />
          ))}
        </div>
      </fieldset>
      <ul className="grid list-disc gap-1 pl-5 text-sm text-muted-foreground">
        <li>{t('banking.reads')}</li>
        <li>{t('banking.cantMove')}</li>
        <li>{t('banking.lasts')}</li>
      </ul>
      <ErrorMessage error={connect.error} />
      <Button className="justify-self-end" disabled={!chosen || leaving} onClick={() => chosen && connect.mutate(chosen)}>
        {leaving ? t('banking.goingToBank') : t('banking.continueTo', { bank: chosen ?? t('banking.theBank') })}
      </Button>
    </div>
  )
}

const BankLogo = ({ bank }: { bank: Bank }) => {
  const [failed, setFailed] = useState(false)
  if (!bank.logo || failed) return <Landmark className="m-1 size-8 shrink-0 text-muted-foreground" aria-hidden />
  return (
    <img src={bank.logo} alt="" className="size-10 shrink-0 rounded-lg bg-white object-contain p-1" onError={() => setFailed(true)} />
  )
}
