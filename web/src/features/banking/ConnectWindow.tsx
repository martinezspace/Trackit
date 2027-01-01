import { ArrowRight, Landmark, ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { ApiError } from '@/api/client'
import { useBanks, useConnectBank, type Bank } from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Hint } from '@/components/Hint'
import { QueryState } from '@/components/QueryState'
import { SearchField } from '@/components/SearchField'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'

/** Choosing a bank, saying what will be read there, and going to it to approve. */
export const ConnectWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const banks = useBanks()

  return (
    <Window title={t('banking.addAccount')} onClose={() => navigate('/banking')}>
      {isNotOpen(banks.error) ? <NotOpenYet /> : <QueryState query={banks}>{(loaded) => <ChooseBank banks={loaded} />}</QueryState>}
    </Window>
  )
}

// Enable Banking gives only accounts linked there by hand, so for now connecting is for few people
const isNotOpen = (error: Error | null) => error instanceof ApiError && error.status === 403

const NotOpenYet = () => {
  const { t } = useTranslation()
  return (
    <>
      <p>{t('banking.notOpenYet')}</p>
      <WindowActions>
        <ButtonLink to="/banking/import">{t('banking.import')}</ButtonLink>
      </WindowActions>
    </>
  )
}

// Fewer are quicker to look through than to search
const manyBanks = 8

const ChooseBank = ({ banks }: { banks: Bank[] }) => {
  const { t } = useTranslation()
  const connect = useConnectBank()
  const [chosen, setChosen] = useState<string>()
  const [text, setText] = useState('')
  const found = banks.filter(({ name }) => name.toLowerCase().includes(text.trim().toLowerCase()))
  // Going to the bank takes a moment after the answer comes
  const leaving = connect.isPending || connect.isSuccess

  return (
    <div className="grid gap-4.5">
      {banks.length >= manyBanks && (
        <SearchField
          label={t('banking.searchBanks', { count: banks.length })}
          value={text}
          onChange={(typed) => {
            setText(typed)
            setChosen(undefined)
          }}
          className=""
        />
      )}
      <fieldset disabled={leaving}>
        <legend className="sr-only">{t('banking.whichBank')}</legend>
        {found.length > 0 ? (
          <div className="grid gap-2 desktop:max-h-80 desktop:grid-cols-2 desktop:overflow-y-auto">
            {found.map((bank) => (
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
        ) : (
          <p className="py-2 text-muted-foreground">{t('banking.noSuchBank')}</p>
        )}
      </fieldset>
      <Hint icon={ShieldCheck} title={t('banking.onlyReads')}>
        {t('banking.onlyReadsHint')}
      </Hint>
      <ErrorMessage error={connect.error} />
      <WindowActions>
        <ButtonLink className="max-desktop:flex-1!" variant="plain" to="/banking/import">
          {t('banking.importInstead')}
        </ButtonLink>
        <Button disabled={!chosen || leaving} onClick={() => chosen && connect.mutate(chosen)}>
          {leaving ? t('banking.goingToBank') : chosen ? t('banking.goTo', { bank: chosen }) : t('banking.goToBank')}
          <ArrowRight aria-hidden />
        </Button>
      </WindowActions>
    </div>
  )
}

const BankLogo = ({ bank }: { bank: Bank }) => {
  const [failed, setFailed] = useState(false)
  if (!bank.logo || failed) return <Landmark className="m-1 size-6 shrink-0 text-muted-foreground" aria-hidden />
  return <img src={bank.logo} alt="" className="size-8 shrink-0 rounded-lg bg-white object-contain p-0.5" onError={() => setFailed(true)} />
}
