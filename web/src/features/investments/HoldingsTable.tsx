import { ArrowDown, ChevronRight, CircleAlert } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import type { TFunction } from 'i18next'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Holding } from '@/api/portfolio'
import { BrokerLogo } from '@/components/BrokerLogo'
import { InfoTip } from '@/components/InfoTip'
import { CashTile, InstrumentTile } from '@/components/InstrumentTile'
import { toneOf, useFormat } from '@/lib/format'
import { useReturnOf } from '@/lib/returns'
import { usePriceText } from '@/lib/usePriceText'
import { combinedHoldings, sortHoldings, type AccountRow, type Sorting } from './rows'
import { Sparkline } from './Sparkline'

type Props = {
  accounts: AccountRow[]
  total: string | null
  /** The period in a few letters, over the small lines */
  periodName: string
  sorting: Sorting
  onSort: (sorting: Sorting) => void
  /** The colours of the circle's slices, by account or by instrument */
  colours: Map<string, string>
  /** Every share by itself, whatever account it's on, as the circle shows them */
  byInstrument: boolean
  highlighted?: string
  onHighlight: (id?: string) => void
  linkToAccount: (id: string) => string
  linkToInstrument: (id: string) => string
}

// What a smaller screen has no room for
const onTablet = 'max-desktop:hidden'
const onComputer = 'max-beside:hidden'

/** Accounts that open to what's inside them, or everything they hold in one list. */
export const HoldingsTable = (props: Props) => {
  const { accounts, total, periodName, sorting, onSort, colours, highlighted, onHighlight } = props
  const { byInstrument, linkToAccount, linkToInstrument } = props
  const { t } = useTranslation()
  const format = useFormat()
  const returnOf = useReturnOf()
  const [toggled, setToggled] = useState<ReadonlySet<string>>(new Set())
  // Pointing at something in an account lights up only its own row here, and its account in the circle
  const [pointingInside, setPointingInside] = useState(false)
  const inCircle = pointingInside ? undefined : highlighted

  // The biggest account starts open
  const startsOpen = accounts.toSorted((a, b) => Number(b.performance.value) - Number(a.performance.value))[0]?.accountId

  const toggle = (id: string) =>
    setToggled((current) => {
      const next = new Set(current)
      if (!next.delete(id)) next.add(id)
      return next
    })

  const everything = {
    holdings: accounts.length === 1 ? accounts[0]!.holdings : combinedHoldings(accounts),
    cash: accounts.some(({ cash }) => cash === null) ? null : String(accounts.reduce((sum, { cash }) => sum + Number(cash), 0)),
  }

  return (
    <table className="w-full border-separate border-spacing-0">
      <thead className="text-sm text-muted-foreground [&_th]:border-b [&_th]:font-normal">
        <tr className="h-10">
          <th className="text-left" scope="col">
            {t(byInstrument ? 'investments.instrument' : 'investments.account')}
          </th>
          <th className={`${onComputer} w-34 text-center`} scope="col">
            {periodName}
          </th>
          <th className={`${onTablet} w-18 text-right beside:w-24`} scope="col">
            {t('investments.shares')}
          </th>
          <th className={`${onComputer} w-28 text-right`} scope="col">
            {t('investments.averagePrice')}
          </th>
          <th className={`${onTablet} w-24 text-right wide:w-28`} scope="col">
            {t('investments.price')}
          </th>
          <th
            className="relative text-right desktop:w-28 beside:w-32"
            scope="col"
            aria-sort={sorting === 'value' ? 'descending' : undefined}
          >
            {/* On a phone, the return is under the value. Both names together may be wider than the column. */}
            <span className="absolute right-0 bottom-0 inline-flex gap-3 desktop:static">
              <SortButton name="value" sorting={sorting} onSort={onSort} />
              <span className="desktop:hidden">
                <SortButton name="return" sorting={sorting} onSort={onSort} />
              </span>
            </span>
          </th>
          <th
            className={`${onTablet} w-28 text-right beside:w-32`}
            scope="col"
            aria-sort={sorting === 'return' ? 'descending' : undefined}
          >
            <SortButton name="return" sorting={sorting} onSort={onSort} />
            <InfoTip name={t('investments.return')}>{t('investments.returnColumnHint')}</InfoTip>
          </th>
        </tr>
      </thead>
      {byInstrument ? (
        <tbody>
          <Contents
            {...everything}
            total={total}
            sorting={sorting}
            colours={colours}
            highlighted={highlighted}
            onHighlight={onHighlight}
            linkToInstrument={linkToInstrument}
          />
        </tbody>
      ) : (
        accounts.map((each) => {
          const { accountId, account, performance, trend, missingOlderTransactions } = each
          const open = (accountId === startsOpen) !== toggled.has(accountId)
          return (
            <tbody key={accountId}>
              <Row
                highlighted={inCircle === accountId}
                onHighlight={(on) => onHighlight(on ? accountId : undefined)}
                name={
                  <>
                    <button
                      type="button"
                      className="relative z-1 -my-1 -ml-2.5 grid h-11 w-8.5 shrink-0 place-items-center rounded-lg text-muted-foreground transition-colors hover:text-foreground"
                      aria-expanded={open}
                      aria-label={t('investments.showInside', { account: account.displayName })}
                      onClick={() => toggle(accountId)}
                    >
                      <ChevronRight className={`transition-transform ${open ? 'rotate-90' : ''}`} size={17} aria-hidden />
                    </button>
                    <Colour colour={colours.get(accountId)} />
                    <BrokerLogo name={account.brokerName} />
                    <span className="min-w-0">
                      {/* The whole row can be clicked, except for the arrow */}
                      <Link
                        className="block font-semibold break-words after:absolute after:inset-0"
                        to={linkToAccount(accountId)}
                        preventScrollReset
                      >
                        {account.displayName}
                        {missingOlderTransactions && (
                          <span className="ml-1.5 inline-block align-[-0.15em] text-primary" title={t('needs.mark')}>
                            <CircleAlert size={15} aria-hidden />
                            <span className="sr-only">, {t('needs.mark')}</span>
                          </span>
                        )}
                      </Link>
                      <span className="block text-sm text-muted-foreground">
                        {account.active
                          ? describeContents(each, t)
                          : t('accounts.closedOnShort', { date: format.date(account.closedOn ?? '') })}
                      </span>
                    </span>
                  </>
                }
                trend={trend}
                value={performance.value}
                gain={{ pct: returnOf(performance), earned: performance.earned }}
                total={total}
              />
              {open && (
                <Contents
                  holdings={each.holdings}
                  cash={each.cash}
                  total={total}
                  sorting={sorting}
                  onHighlight={(id) => {
                    setPointingInside(id !== undefined)
                    onHighlight(id && accountId)
                  }}
                  linkToInstrument={linkToInstrument}
                  inside
                />
              )}
            </tbody>
          )
        })
      )}
    </table>
  )
}

/** Which part of the circle a row is */
const Colour = ({ colour }: { colour: string | undefined }) =>
  colour && <span className="h-6.5 w-1 shrink-0 rounded-sm" style={{ background: colour }} aria-hidden />

const describeContents = ({ holdings, cash, importing }: AccountRow, t: TFunction) => {
  if (importing) return t('investments.importingShort')
  const count = holdings.length
  const hasCash = cash !== null && Number(cash) > 0
  if (count === 0) return t(hasCash ? 'investments.onlyCash' : 'investments.nothingHeld')
  return t(hasCash ? 'investments.instrumentsAndCash' : 'investments.instruments', { count })
}

type SortButtonProps = Pick<Props, 'sorting' | 'onSort'> & { name: Sorting }

const SortButton = ({ name, sorting, onSort }: SortButtonProps) => {
  const { t } = useTranslation()
  const chosen = sorting === name
  return (
    <button
      type="button"
      className="inline-flex min-h-11 items-center gap-1 hover:text-foreground aria-pressed:font-semibold aria-pressed:text-foreground desktop:min-h-8"
      aria-pressed={chosen}
      onClick={() => onSort(name)}
    >
      {chosen && <ArrowDown size={13} aria-hidden />}
      {t(`investments.${name}`)}
    </button>
  )
}

type ContentsProps = {
  holdings: Holding[]
  cash: string | null
  total: string | null
  sorting: Sorting
  /** Only when they're parts of the circle themselves */
  colours?: Map<string, string>
  highlighted?: string
  onHighlight: (id?: string) => void
  linkToInstrument: (id: string) => string
  /** Under its account's row */
  inside?: boolean
}

const Contents = (props: ContentsProps) => {
  const { holdings, cash, total, sorting, colours, highlighted, onHighlight, linkToInstrument, inside = false } = props
  const { t } = useTranslation()
  const format = useFormat()
  const priceText = usePriceText()
  // A holding too small for a slice of its own belongs to the rest
  const partOf = (id: string) => (!colours || colours.has(id) ? id : 'rest')
  return (
    <>
      {sortHoldings(holdings, sorting).map((holding) => {
        const { instrumentId } = holding
        const part = partOf(instrumentId)
        const pricedIn = holding.priceCurrency
        return (
          <Row
            key={instrumentId}
            inside={inside}
            highlighted={highlighted === part}
            onHighlight={(on) => onHighlight(on ? part : undefined)}
            name={
              <>
                <Colour colour={colours?.get(part)} />
                <InstrumentTile id={instrumentId} name={holding.name} />
                <span className="min-w-0">
                  <Link className="block font-medium break-words after:absolute after:inset-0" to={linkToInstrument(instrumentId)}>
                    {holding.name}
                  </Link>
                  <HoldingDetails holding={holding} />
                </span>
              </>
            }
            trend={holding.trend}
            // The number of shares would give the hidden amount away
            shares={format.hidden ? null : format.quantity(holding.quantity)}
            averagePrice={priceText(holding.averagePrice, pricedIn)}
            price={priceText(holding.price, pricedIn)}
            value={holding.performance.value}
            gain={{ pct: holding.heldReturnPct, earned: holding.heldProfit }}
            total={total}
          />
        )
      })}
      {(cash === null || Number(cash) !== 0) && (
        <Row
          inside={inside}
          highlighted={highlighted === 'cash'}
          onHighlight={(on) => onHighlight(on ? 'cash' : undefined)}
          name={
            <>
              <Colour colour={colours?.get('cash')} />
              <CashTile />
              <span>
                <span className="block font-medium">{t('investments.cash')}</span>
                <span className="block text-sm text-muted-foreground">{t('investments.atBroker')}</span>
              </span>
            </>
          }
          value={cash}
          total={total}
        />
      )}
    </>
  )
}

const HoldingDetails = ({ holding }: { holding: Holding }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const priceText = usePriceText()
  const { ticker, quantity, price, priceCurrency, priceDate, priceSource } = holding

  const worth = () => {
    if (price === null || priceCurrency === null) return t('investments.noPrice')
    const each = priceText(price, priceCurrency)
    // The number of shares would give the hidden amount away
    return format.hidden ? each : `${format.quantity(quantity)} × ${each}`
  }

  return (
    <span className="block text-sm text-muted-foreground">
      {/* On a wide screen they have columns of their own */}
      <span className="desktop:hidden">{worth()}</span>
      <span className="max-desktop:hidden">{ticker}</span>
      {priceSource === 'TRADE' && priceDate && (
        <span className="block">{t('investments.priceFromTrade', { day: format.date(priceDate) })}</span>
      )}
    </span>
  )
}

type RowProps = {
  name: ReactNode
  total: string | null
  trend?: string[]
  shares?: ReactNode
  averagePrice?: ReactNode
  price?: ReactNode
  value: string | null
  /** Not for cash, which doesn't earn anything by itself */
  gain?: { pct: string | null; earned: string | null }
  highlighted: boolean
  onHighlight: (on: boolean) => void
  inside?: boolean
}

const Row = (props: RowProps) => {
  const { name, total, trend, shares, averagePrice, price, value, gain, highlighted, onHighlight, inside } = props
  const [pointed, setPointed] = useState(false)
  const format = useFormat()
  const share = value !== null && Number(total) > 0 ? Number(value) / Number(total) : null

  return (
    <tr
      className={`relative transition-colors [&>td]:border-b [&>td]:py-2 ${highlighted || pointed ? 'bg-accent' : ''}`}
      onPointerEnter={() => {
        setPointed(true)
        onHighlight(true)
      }}
      onPointerLeave={() => {
        setPointed(false)
        onHighlight(false)
      }}
    >
      <td>
        <div className={`flex min-h-9 items-center gap-3 leading-snug ${inside ? 'pl-3 desktop:pl-7' : ''}`}>{name}</div>
      </td>
      <td className={`${onComputer} text-center`}>{trend && <Sparkline values={trend} />}</td>
      <td className={`${onTablet} pl-2 text-right whitespace-nowrap`}>{shares}</td>
      <td className={`${onComputer} pl-2 text-right whitespace-nowrap text-muted-foreground`}>{averagePrice}</td>
      <td className={`${onTablet} pl-2 text-right whitespace-nowrap`}>{price}</td>
      <td className="pl-2 text-right leading-snug whitespace-nowrap">
        <span className="block font-semibold">{format.money(value)}</span>
        <span className="block text-sm text-muted-foreground max-desktop:hidden">{share === null ? '' : format.share(share)}</span>
        {/* There's no room for the last column on a phone */}
        {gain && <span className={`block text-sm desktop:hidden ${toneOf(gain.pct)}`}>{format.percentChange(gain.pct)}</span>}
      </td>
      <td className={`${onTablet} text-right leading-snug whitespace-nowrap`}>
        {gain && (
          <>
            <span className={`block font-semibold ${toneOf(gain.pct)}`}>{format.percentChange(gain.pct)}</span>
            <span className={`block text-sm ${toneOf(gain.earned)}`}>{format.change(gain.earned)}</span>
          </>
        )}
      </td>
    </tr>
  )
}
