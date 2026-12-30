import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Field } from '@/components/Field'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { matchOf, withField, withWord, type ColumnMatch, type DateOrder, type DecimalMark, type FileMatch } from '@/lib/matching'

type Choice = { value: string; text: string }

type Props = {
  file: FileMatch
  /** What a column can be */
  fields: Choice[]
  /** What a word in the column with the kind of row can mean */
  kinds: Choice[]
  onChange: (match: ColumnMatch) => void
}

const dateOrders: DateOrder[] = ['DAY_FIRST', 'MONTH_FIRST', 'YEAR_FIRST']
const decimalMarks: DecimalMark[] = ['COMMA', 'POINT']

/** Says what each column of a file is, and what its words mean. What it leads to is shown by whoever uses this. */
export const MatchColumns = ({ file, fields, kinds, onChange }: Props) => {
  const { t } = useTranslation()

  return (
    // A file like one matched before only needs a look at the result, so this is folded
    <details open={!file.remembered}>
      <summary
        className={
          file.remembered ? 'mb-4 flex min-h-11 w-fit cursor-pointer items-center rounded-md font-medium text-primary hover:underline' : 'hidden'
        }
      >
        {t('match.showColumns')}
      </summary>
      <div className="grid gap-6">
        <Part title={t('match.columns')} hint={t('match.columnsHint')}>
          <ul className="divide-y">
            {file.columns.map(({ index, name, examples, field }) => {
              const shown = name ?? t('match.column', { number: index + 1 })
              return (
                <Row key={index} name={shown} about={examples.join(' · ')}>
                  <NativeSelect
                    className={`w-full ${field ? '' : 'text-muted-foreground'}`}
                    aria-label={shown}
                    value={field ?? ''}
                    onChange={(event) => onChange(withField(file, index, event.target.value || undefined))}
                  >
                    <NativeSelectOption value="">{t('match.notUsed')}</NativeSelectOption>
                    <Options choices={fields} />
                  </NativeSelect>
                </Row>
              )
            })}
          </ul>
        </Part>

        {file.words.length > 0 && (
          <Part title={t('match.words')} hint={t('match.wordsHint')}>
            <ul className="divide-y">
              {file.words.map(({ word, count, meaning }) => (
                <Row key={word} name={word} about={t('match.rows', { count })}>
                  <NativeSelect
                    // Its rows aren't added until it has an answer
                    className={`w-full ${meaning ? '' : '[&>select]:border-primary'}`}
                    aria-label={word}
                    value={meaning ?? ''}
                    onChange={(event) => onChange(withWord(file, word, event.target.value))}
                  >
                    {!meaning && (
                      <NativeSelectOption value="" disabled>
                        {t('match.chooseKind')}
                      </NativeSelectOption>
                    )}
                    <Options choices={kinds} />
                  </NativeSelect>
                </Row>
              ))}
            </ul>
          </Part>
        )}

        <Part title={t('match.written')} hint={t('match.writtenHint')}>
          <div className="grid gap-4 desktop:grid-cols-2">
            <Field label={t('match.dates')}>
              {(ids) => (
                <NativeSelect
                  {...ids}
                  className="w-full"
                  value={file.dateOrder}
                  onChange={(event) => onChange({ ...matchOf(file), dateOrder: event.target.value as DateOrder })}
                >
                  <Options choices={dateOrders.map((value) => ({ value, text: t(`match.dateOrder.${value}`) }))} />
                </NativeSelect>
              )}
            </Field>
            <Field label={t('match.numbers')}>
              {(ids) => (
                <NativeSelect
                  {...ids}
                  className="w-full"
                  value={file.decimalMark}
                  onChange={(event) => onChange({ ...matchOf(file), decimalMark: event.target.value as DecimalMark })}
                >
                  <Options choices={decimalMarks.map((value) => ({ value, text: t(`match.decimalMark.${value}`) }))} />
                </NativeSelect>
              )}
            </Field>
            {file.sheets.length > 1 && (
              <Field label={t('match.sheet')}>
                {(ids) => (
                  <NativeSelect {...ids} className="w-full" value={file.sheet} onChange={(event) => onChange({ sheet: Number(event.target.value) })}>
                    <Options choices={file.sheets.map((name, index) => ({ value: String(index), text: name }))} />
                  </NativeSelect>
                )}
              </Field>
            )}
            <Field label={t('match.headerRow')}>
              {(ids) => (
                <NativeSelect
                  {...ids}
                  className="w-full"
                  value={file.headerRow}
                  // What was matched belonged to other names
                  onChange={(event) => onChange({ sheet: file.sheet, headerRow: Number(event.target.value) })}
                >
                  <NativeSelectOption value={0}>{t('match.noHeader')}</NativeSelectOption>
                  <Options
                    choices={file.topRows.map(({ number, cells }) => ({ value: String(number), text: t('match.row', { number, text: cells.join(', ') }) }))}
                  />
                </NativeSelect>
              )}
            </Field>
          </div>
        </Part>
      </div>
    </details>
  )
}

const Options = ({ choices }: { choices: Choice[] }) =>
  choices.map(({ value, text }) => (
    <NativeSelectOption key={value} value={value}>
      {text}
    </NativeSelectOption>
  ))

const Part = ({ title, hint, children }: { title: string; hint: string; children: ReactNode }) => (
  <section aria-label={title}>
    <h3 className="font-semibold">{title}</h3>
    <p className="mb-2 text-sm text-muted-foreground">{hint}</p>
    {children}
  </section>
)

/** Something from the file, and the choice of what it is. */
const Row = ({ name, about, children }: { name: string; about: string; children: ReactNode }) => (
  <li className="grid items-center gap-x-4 gap-y-1.5 py-2.5 desktop:grid-cols-[1fr_250px]">
    <span className="min-w-0">
      <span className="block font-semibold break-words">{name}</span>
      {about && <span className="block truncate text-sm text-muted-foreground">{about}</span>}
    </span>
    {children}
  </li>
)
