import { ArrowDown, ChevronDown, ChevronRight } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import type { TFunction } from 'i18next'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Holding } from '@/api/portfolio'
import { BrokerLogo } from '@/components/BrokerLogo'
import { InfoTip } from '@/components/InfoTip'
import { InstrumentTile } from '@/components/InstrumentTile'
import { toneOf, unknown, useFormat } from '@/lib/format'
import { heldReturnOf, useReturnOf, useReturnText, type ShownReturn } from '@/lib/returns'
import { sortHoldings, type AccountRow, type Sorting } from './rows'
import { Sparkline } from './Sparkline'

type Props = {
  accounts: AccountRow[]
  total: string | null
  periodName: string
  sorting: Sorting
  onSort: (sorting: Sorting) => void
  /** The colours of the circle's slices, by instrument. Only while the circle shows instruments. */
  colours: Map<string, string>
  /** What the circle's slices are */
  byInstrument: boolean
  highlighted?: string
  onHighlight: (id?: string) => void
  linkToAccount: (id: string) => string
  linkToInstrument: (id: string) => string
}

const hiddenOnPhone = 'hidden desktop:table-cell'

/** Accounts that open to what's inside them. With one account, only what's inside. */
export const HoldingsTable = (props: Props) => {
  const { accounts, total, periodName, sorting, onSort, colours, highlighted, onHighlight } = props
  const { byInstrument, linkToAccount, linkToInstrument } = props
  const { t } = useTranslation()
  const format = useFormat()
  const returnOf = useReturnOf()
  const [toggled, setToggled] = useState<ReadonlySet<string>>(new Set())
  // Pointing at something in an account lights up only its own row here, and its slice in the circle
  const [pointingInside, setPointingInside] = useState(false)
  const inCircle = pointingInside ? undefined : highlighted

  const only = accounts.length === 1 ? accounts[0] : undefined
  // The biggest account starts open
  const startsOpen = accounts.toSorted((a, b) => Number(b.performance.value) - Number(a.performance.value))[0]?.accountId

  const toggle = (id: string) =>
    setToggled((current) => {
      const next = new Set(current)
      if (!next.delete(id)) next.add(id)
      return next
    })

  return (
    <table className="w-full border-separate border-spacing-0">
      <thead className="text-sm text-muted-foreground [&_th]:border-b [&_th]:pb-2 [&_th]:font-normal">
        <tr className="h-11">
          <th className="text-left" scope="col">
            {t(only ? 'investments.instrument' : 'investments.account')}
          </th>
          <th className={`${hiddenOnPhone} w-42.5 text-center`} scope="col">
            {periodName}
          </th>
          <th className={`${hiddenOnPhone} w-28 text-right`} scope="col">
            {t('investments.shares')}
          </th>
          <th className={`${hiddenOnPhone} w-32 text-right`} scope="col">
            {t('investments.averagePrice')}
          </th>
          <th className={`${hiddenOnPhone} w-32 text-right`} scope="col">
            {t('investments.price')}
          </th>
          <th className="relative text-right desktop:w-34" scope="col" aria-sort={sorting === 'value' ? 'descending' : undefined}>
            {/* On a phone, the return is under the value. Both names together may be wider than the column. */}
            <span className="absolute right-0 bottom-0 inline-flex gap-3 desktop:static">
              <SortButton name="value" sorting={sorting} onSort={onSort} />
              <span className="desktop:hidden">
                <SortButton name="return" sorting={sorting} onSort={onSort} />
              </span>
            </span>
          </th>
          <th
            className={`${hiddenOnPhone} w-34 text-right`}
            scope="col"
            aria-sort={sorting === 'return' ? 'descending' : undefined}
          >
            <SortButton name="return" sorting={sorting} onSort={onSort} />
            <InfoTip name={t('investments.return')}>{t('investments.returnColumnHint')}</InfoTip>
          </th>
          <th className="w-8 desktop:w-11">
            <span className="sr-only">{t('investments.open')}</span>
          </th>
        </tr>
      </thead>
      {only ? (
        <tbody>
          <Contents
            account={only}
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
          const { accountId, account, performance, trend } = each
          const open = (accountId === startsOpen) !== toggled.has(accountId)
          return (
            <tbody key={accountId}>
              <Row
                highlighted={inCircle === accountId}
                onHighlight={(on) => onHighlight(on ? accountId : undefined)}
                name={
                  <>
                    <BrokerLogo name={account.brokerName} />
                    <span className="min-w-0">
                      {/* The whole row can be clicked, except for the arrow */}
                      <Link
                        className="block font-semibold break-words after:absolute after:inset-0"
                        to={linkToAccount(accountId)}
                        preventScrollReset
                      >
                        {account.displayName}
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
                gain={{ shown: returnOf(performance), earned: performance.earned }}
                total={total}
              >
                <button
                  type="button"
                  className="relative -mr-2.5 grid size-11 place-items-center rounded-lg text-muted-foreground transition-colors hover:bg-card hover:text-foreground"
                  aria-expanded={open}
                  aria-label={t('investments.showInside', { account: account.displayName })}
                  onClick={() => toggle(accountId)}
                >
                  <ChevronDown className={`transition-transform ${open ? 'rotate-180' : ''}`} size={20} aria-hidden />
                </button>
              </Row>
              {open && (
                <Contents
                  account={each}
                  total={total}
                  sorting={sorting}
                  colours={colours}
                  // While the circle shows instruments, pointing at one there marks it here
                  highlighted={inCircle}
                  onHighlight={(id) => {
                    setPointingInside(id !== undefined)
                    onHighlight(id && !byInstrument ? accountId : id)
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

type Translate = TFunction

const describeContents = ({ holdings, cash, importing }: AccountRow, t: Translate) => {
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
      className="inline-flex min-h-11 items-center gap-1 hover:text-foreground aria-pressed:text-foreground desktop:min-h-8"
      aria-pressed={chosen}
      onClick={() => onSort(name)}
    >
      {t(`investments.${name}`)}
      {chosen && <ArrowDown size={14} aria-hidden />}
    </button>
  )
}

type ContentsProps = {
  account: AccountRow
  total: string | null
  sorting: Sorting
  colours: Map<string, string>
  highlighted?: string
  onHighlight: (id?: string) => void
  linkToInstrument: (id: string) => string
  /** Under its account's row */
  inside?: boolean
}

const Contents = (props: ContentsProps) => {
  const { account, total, sorting, colours, highlighted, onHighlight, linkToInstrument, inside = false } = props
  const { t } = useTranslation()
  const format = useFormat()
  const { holdings, cash } = account
  return (
    <>
      {sortHoldings(holdings, sorting).map((holding) => (
        <Row
          key={holding.instrumentId}
          inside={inside}
          highlighted={highlighted === holding.instrumentId}
          onHighlight={(on) => onHighlight(on ? holding.instrumentId : undefined)}
          name={
            <>
              <InstrumentTile id={holding.instrumentId} name={holding.name} colour={colours.get(holding.instrumentId)} />
              <span className="min-w-0">
                <Link
                  className="block font-semibold break-words after:absolute after:inset-0"
                  to={linkToInstrument(holding.instrumentId)}
                >
                  {holding.name}
                </Link>
                <HoldingDetails holding={holding} />
              </span>
            </>
          }
          trend={holding.trend}
          // The number of shares would give the hidden amount away
          shares={format.hidden ? null : format.quantity(holding.quantity)}
          // Both are in the currency the instrument trades in
          averagePrice={
            holding.averagePrice === null || holding.priceCurrency === null
              ? unknown
              : format.price(holding.averagePrice, holding.priceCurrency)
          }
          price={
            holding.price === null || holding.priceCurrency === null
              ? unknown
              : format.price(holding.price, holding.priceCurrency)
          }
          value={holding.performance.value}
          gain={{ shown: heldReturnOf(holding), earned: holding.heldProfit }}
          total={total}
        >
          <ChevronRight className="ml-auto text-muted-foreground desktop:mr-3" size={18} aria-hidden />
        </Row>
      ))}
      {(cash === null || Number(cash) !== 0) && (
        <Row
          inside={inside}
          highlighted={highlighted === 'cash'}
          onHighlight={(on) => onHighlight(on ? 'cash' : undefined)}
          name={
            <>
              <span
                className="grid size-9 shrink-0 place-items-center rounded-lg bg-(--chart-cash) text-xs font-semibold text-white"
                aria-hidden
              >
                zł
              </span>
              <span>
                <span className="block font-semibold">{t('investments.cash')}</span>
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
  const { ticker, quantity, price, priceCurrency, priceDate, priceSource } = holding

  const priceText = () => {
    if (price === null || priceCurrency === null) return t('investments.noPrice')
    const each = format.price(price, priceCurrency)
    // The number of shares would give the hidden amount away
    return format.hidden ? each : `${format.quantity(quantity)} × ${each}`
  }

  return (
    <span className="block text-sm text-muted-foreground">
      {ticker}
      {/* On a wide screen they have columns of their own */}
      <span className="desktop:hidden">
        {ticker && ', '}
        {priceText()}
      </span>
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
  gain?: { shown: ShownReturn; earned: string | null }
  highlighted: boolean
  onHighlight: (on: boolean) => void
  inside?: boolean
  children?: ReactNode
}

const Row = (props: RowProps) => {
  const { name, total, trend, shares, averagePrice, price, value, gain, highlighted, onHighlight, inside } = props
  const [pointed, setPointed] = useState(false)
  const format = useFormat()
  const returnText = useReturnText()
  const share = value !== null && Number(total) > 0 ? Number(value) / Number(total) : null

  return (
    <tr
      className={`relative transition-colors [&>td]:border-b [&>td]:py-2.5 ${highlighted || pointed ? 'bg-accent' : ''}`}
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
        <div className={`flex items-center gap-2.5 desktop:gap-3.25 ${inside ? 'ml-1 border-l-2 pl-2.5 desktop:ml-4.5 desktop:pl-4' : ''}`}>
          {name}
        </div>
      </td>
      <td className={`${hiddenOnPhone} text-center`}>{trend && <Sparkline values={trend} />}</td>
      <td className={`${hiddenOnPhone} pl-2 text-right whitespace-nowrap`}>{shares}</td>
      <td className={`${hiddenOnPhone} pl-2 text-right whitespace-nowrap text-muted-foreground`}>{averagePrice}</td>
      <td className={`${hiddenOnPhone} pl-2 text-right whitespace-nowrap`}>{price}</td>
      <td className="pl-2 text-right align-middle whitespace-nowrap">
        <span className="block font-semibold">{format.money(value)}</span>
        <span className="hidden text-sm text-muted-foreground desktop:block">
          {share === null ? '' : format.share(share)}
        </span>
        {/* There's no room for the last column on a phone */}
        {gain && (
          <span className={`block text-sm font-semibold desktop:hidden ${toneOf(gain.shown.pct)}`}>
            {returnText(gain.shown, 'short')}
          </span>
        )}
      </td>
      <td className={`${hiddenOnPhone} text-right whitespace-nowrap`}>
        {gain && (
          // A time-weighted return and the money can have different signs, when money was added before a rise or a fall
          <>
            <span className={`block font-semibold ${toneOf(gain.shown.pct)}`}>{returnText(gain.shown, 'short')}</span>
            <span className={`block text-sm ${toneOf(gain.earned)}`}>{format.change(gain.earned)}</span>
          </>
        )}
      </td>
      <td className="text-right">{props.children}</td>
    </tr>
  )
}
