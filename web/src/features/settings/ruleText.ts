import type { TFunction } from 'i18next'
import type { Rule } from '@/api/rules'

/** What a rule looks for: a shop or a person, an account by the name the rule got, or words in the description */
export const ruleTitle = ({ matchField, matchPattern, name }: Pick<Rule, 'matchField' | 'matchPattern' | 'name'>, t: TFunction) => {
  if (matchField === 'PAYEE') return matchPattern
  if (matchField === 'ACCOUNT') return name
  return t('rules.words', { words: matchPattern })
}

const waysOf = { DESCRIPTION: 'rules.byDescription', MERCHANT: 'rules.byShop', BOTH: 'rules.byWords', ACCOUNT: 'rules.byAccount', PAYEE: 'rules.byPayee' } as const

export const ruleWay = ({ matchField, direction }: Pick<Rule, 'matchField' | 'direction'>, t: TFunction) =>
  [t(waysOf[matchField]), direction && t(direction === 'INBOUND' ? 'rules.onlyIn' : 'rules.onlyOut')].filter(Boolean).join(', ')
