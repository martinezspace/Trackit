import type { Life } from './banking'
import type { Plan } from './investing'
import { say } from './say'

// Made-up people, shops and companies. The bank account numbers can't exist either: their check digits are wrong.

export const yourPlans: Plan[] = [
  {
    id: 'xtb', name: say('Long term', 'Długi termin'), type: 'BROKERAGE', broker: 'XTB', dayOfMonth: 11, monthly: 1400,
    buys: ['world', 'norvik', 'world', 'harbor', 'world', 'pixel', 'emerging', 'solara'],
    extra: [{ ago: 96, side: 'SELL', instrumentId: 'pixel', share: 0.5 }, { ago: 88, side: 'BUY', instrumentId: 'world', share: 0.9 }],
  },
  {
    id: 'ike', name: 'IKE', type: 'IKE', broker: 'mBank', dayOfMonth: 11, monthly: 900, startMonth: 3,
    buys: ['world', 'bonds', 'world', 'norvik'],
    extra: [{ ago: 5, side: 'BUY', instrumentId: 'bonds', share: 0.95 }],
  },
  { id: 'ppk', name: 'PPK', type: 'PPK', broker: 'Nationale-Nederlanden', dayOfMonth: 15, monthly: 340, startMonth: 6, buys: ['pension'], fractions: true },
]

export const kasiaPlans: Plan[] = [
  { id: 'kasia-ike', name: 'IKE', type: 'IKE', broker: 'XTB', dayOfMonth: 9, monthly: 700, buys: ['world', 'emerging', 'world', 'bonds'] },
]

export const yourLife: Life = {
  seed: 5,
  own: [{ id: 'own-sport', name: 'Sport' }],
  rules: [
    { field: 'PAYEE', pattern: 'Fit Point', direction: 'OUTBOUND', code: 'own-sport' },
    { field: 'PAYEE', pattern: 'Maria Zielińska', direction: 'OUTBOUND', code: 'HOUSING' },
    { field: 'BOTH', pattern: 'kawiarnia', code: 'EATING_OUT' },
  ],
  accounts: [
    { id: 'everyday', name: say('Everyday', 'Codzienne'), number: 'PL00000000000000000000001024', type: 'CURRENT', start: 6200 },
    { id: 'savings', name: say('Savings', 'Oszczędności'), number: 'PL00000000000000000000002048', type: 'SAVINGS', start: 14000 },
  ],
  saved: 900,
  regulars: [
    { payee: 'Northlight Studio', code: 'SALARY', dayOfMonth: 10, amount: 9850, before: { amount: 9200, ago: 330 }, income: true },
    { payee: 'Maria Zielińska', code: 'HOUSING', dayOfMonth: 1, amount: 2500, before: { amount: 2300, ago: 250 } },
    { payee: 'Bright Power', code: 'BILLS', dayOfMonth: 18, amount: 165, varies: 0.3 },
    { payee: 'FiberNet', code: 'BILLS', dayOfMonth: 5, amount: 69 },
    { payee: 'Mobilo', code: 'BILLS', dayOfMonth: 22, amount: 35 },
    { payee: 'Fit Point', code: 'own-sport', dayOfMonth: 3, amount: 129 },
    { payee: 'Filmio', code: 'SUBSCRIPTIONS', dayOfMonth: 14, amount: 55, before: { amount: 43, ago: 80 } },
    { payee: 'Songbird', code: 'SUBSCRIPTIONS', dayOfMonth: 20, amount: 23.99 },
    { payee: 'Lingo Daily', code: 'SUBSCRIPTIONS', dayOfMonth: 7, amount: 39.99, endedAgo: 150 },
    { payee: 'XTB', code: 'INVESTING', dayOfMonth: 11, amount: 1400 },
    { payee: 'mBank', code: 'INVESTING', dayOfMonth: 11, amount: 900 },
  ],
  habits: [
    { payees: ['Fresh Corner', 'Zielony Rynek', 'Bread & Co'], code: 'GROCERIES', perMonth: 13, from: 18, to: 210 },
    { payees: ['Pizzeria Luna', 'Noodle Bar 7', 'Kawiarnia Pod Lipą'], code: 'EATING_OUT', perMonth: 7, from: 16, to: 120, weekends: true },
    { payees: ['City Transport', 'GoRide'], code: 'TRANSPORT', perMonth: 7, from: 5, to: 55 },
    { payees: ['Woolly Store', 'HomeLine', 'Paper & Ink'], code: 'SHOPPING', perMonth: 2.2, from: 40, to: 420 },
    { payees: ['Kino Orion', 'Teatr Mały'], code: 'ENTERTAINMENT', perMonth: 1.3, from: 28, to: 130, weekends: true },
    { payees: ['Apteka Przy Parku'], code: 'HEALTH', perMonth: 0.8, from: 15, to: 110 },
  ],
  once: [
    { ago: 172, payee: 'Lake House Rentals', code: 'TRAVEL', amount: 4800, note: say('A week at the lake, four of us', 'Tydzień nad jeziorem, w czwórkę') },
    { ago: 169, payee: 'Adam Kowalski', code: 'FAMILY_FRIENDS', amount: 1200, income: true, paysBack: 172 },
    { ago: 168, payee: 'Ola Nowak', code: 'FAMILY_FRIENDS', amount: 1200, income: true, paysBack: 172 },
    { ago: 166, payee: 'Tomek Wiśniewski', code: 'FAMILY_FRIENDS', amount: 1200, income: true, paysBack: 172 },
    { ago: 60, payee: 'Woolly Store', code: 'REFUNDS', amount: 189, income: true },
    { ago: 44, payee: 'Ola Nowak', code: 'FAMILY_FRIENDS', amount: 85, income: true },
    { ago: 23, payee: 'Studio 14', code: null, amount: 90 },
    { ago: 16, payee: 'Studio 14', code: null, amount: 90 },
    { ago: 12, payee: 'Green Door', code: null, amount: 146.5 },
    { ago: 9, payee: 'Studio 14', code: null, amount: 90 },
    { ago: 4, payee: 'Green Door', code: null, amount: 62 },
    { ago: 2, payee: 'Marek Lis', code: null, amount: 250 },
  ],
}

export const yourLimits = [
  { categoryId: 'cat-GROCERIES', amount: 1500 },
  { categoryId: 'cat-EATING_OUT', amount: 400 },
  { categoryId: 'cat-SHOPPING', amount: 700 },
  { categoryId: 'cat-HOUSING', amount: 2500 },
  { categoryId: 'cat-ENTERTAINMENT', amount: 200 },
]

/** What the household wants to spend at most, by the category's code */
export const sharedLimits = [
  { code: 'GROCERIES', name: null, amount: 2400 },
  { code: 'EATING_OUT', name: null, amount: 800 },
  { code: 'SHOPPING', name: null, amount: 900 },
]

export const kasiaLife: Life = {
  seed: 8,
  accounts: [{ id: 'kasia-everyday', name: say('Shared costs', 'Wspólne koszty'), number: 'PL00000000000000000000004096', type: 'CURRENT', start: 9000 }],
  regulars: [
    { payee: 'Blue Kite Agency', code: 'SALARY', dayOfMonth: 28, amount: 5200, income: true },
    { payee: 'Mruczek Vet', code: 'OTHER_SPENDING', dayOfMonth: 16, amount: 120, every: 3 },
  ],
  habits: [
    { payees: ['Fresh Corner', 'Zielony Rynek'], code: 'GROCERIES', perMonth: 12, from: 25, to: 240 },
    { payees: ['HomeLine', 'Garden House'], code: 'SHOPPING', perMonth: 2.5, from: 40, to: 480 },
    { payees: ['Sushi Mori', 'Pizzeria Luna'], code: 'EATING_OUT', perMonth: 4, from: 35, to: 160, weekends: true },
    { payees: ['GoRide', 'Fuel Stop'], code: 'TRANSPORT', perMonth: 4, from: 15, to: 260 },
  ],
  once: [],
}
