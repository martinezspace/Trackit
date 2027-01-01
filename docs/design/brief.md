# Design brief

Written for the first design. For the [redesign](../project/decisions.md#redesign) the goal and the rules still hold, and the look is the one under [Figma file](#figma-file), built in `web/`. Rules learned from other apps are in [other apps](../project/comparison.md#what-people-say-about-their-design).

For the Figma work in milestone 1. The list of what to draw is in [screens](screens.md).

## Goal

TrackIt should answer "how am I doing?" within a few seconds of opening, and look good enough that people enjoy opening it.

**Feel:** calm, precise and modern. Money is personal, so the app should reassure rather than excite. No flashing prices, confetti or casino energy.

## References

We start from our own directions in Figma, not from screenshots. If none of them feels right, Marcin adds references to `docs/design/references/`.

| App | Why it was mentioned |
|---|---|
| Zecca | The best-looking Polish competitor |
| Blossom | How trade posts work |
| Portfeo | Example of a dated, dull look to avoid |

## First step: choose a direction

The same dashboard in 2-3 clearly different styles, with the same made-up data so they can be compared fairly. Starting points, not final:

1. **Quiet**: lots of space, one accent colour, large numbers, almost no borders.
2. **Dense**: more on screen at once, compact tables, for people who check details.
3. **Warm**: softer shapes and colour, closer to a lifestyle app, where social feels at home.

Each is shown in light and dark, on desktop and phone. You pick one or combine parts before anything else is drawn.

## Rules

**Numbers**
- Digits have equal width, so columns line up.
- Currency is always visible, formatted for the language: `1 234,56 zł` in Polish, `PLN 1,234.56` in English.
- Show how old a value is when it isn't from today.
- Missing values say "no price", never 0.

**Profit and loss**
- Never colour alone. Always add a sign or arrow, for people who can't tell red from green.
- Growth and return are labelled separately, because deposits also make net worth grow.

**Charts**
- Every chart answers one question, which is its title.
- Colours come from tokens and work in both themes.
- Exact values are shown on hover or tap, and the same data is available as a table.

**Privacy**
- One tap hides all amounts, for using the app around other people.
- Anything others can see has a visible marker and a "view as follower" preview.
- Private items and partner sharing look clearly different.

**Accessibility**
- Text contrast meets WCAG AA in both themes.
- Everything works with a keyboard, and focus is visible.
- Touch targets are at least 44 px on phones.

## Language

Polish text is often longer than English, so every component must handle about 30% more text. Test each screen in both.

Use plain words. "Profit" rather than "P&L", and explain terms such as FIFO where they first appear.

## Ready for mobile

- Colours, spacing, type and radius are design tokens, shared later with React Native.
- Navigation has a phone version from the start: a sidebar on desktop, a bottom bar on phones.
- No feature may depend on hovering.

## Figma file

[TrackIt designs, round 3](https://www.figma.com/design/6RY1rZg1Eev6pcaCwxVnK4) has round 9, from 31 December 2026: Fine lines, the chosen design, as TrackOwn, with everything chosen so far. The numbers are made up.

It uses IBM Plex Sans, rows of 46 px and one grid of thin straight lines from edge to edge. Buttons and fields have corners of 12 px, boxes 14 px and windows 20 px. A soft light lies over the chart and the circle, which has names around it.

There are twelve boards, from left to right:

| Board | What's on it |
|---|---|
| Logo | The logo in the four palettes: large, in the menu, on a phone, in a browser, from 64 to 16 px and in one colour |
| Home | As it opens, with every panel on, household, Edit Home, the first visit |
| Investments | The circle by account, by holding and for one account, one share, transactions, income and tax, treasury bonds, importing, adding an account |
| Banking | Overview, transactions, budget, recurring, household, sorting, connecting a bank, who paid back |
| Social and Profile | Posts, one post, writing one, people, notifications, the profile, someone else's page |
| Settings | Colours, language and currency, accounts, rules, household, data, deleting an account |
| Landing page and Features | The landing page, Features, the demo with its tour, the privacy policy, logging in |
| Windows | Every other window, each on a computer and a phone |
| Tablet | The main pages upright, and three of them on its side |
| Po polsku | The landing page and the main pages in Polish |
| Pieces and states | The circle, buttons, fields, calendar, loading, failed, empty, messages, an address that doesn't exist, a page that stopped working |
| Colours | Investments and Home in the four palettes it starts with |

Everything is drawn in Dusk. Home, the landing page and the small pieces are also in Day.

| Palette | Colours |
|---|---|
| Dusk | Dark: blue-grey with sand |
| Night | Dark: almost black with amber |
| Graphite | Dark: neutral grey with blue |
| Day | Light: warm paper with copper |

Lake, Snow, Mist and Rose are in the source too, for later. Text has a contrast of at least 4.5 to 1 in every palette, and the parts of the circle at least 3 to 1 on the page behind it, also where the light is strongest. Parts next to each other can also be told apart by people who are colour-blind.

The boards are made from pages in `/home/marcin/trackit-designs/redesign/round-9`, outside this repo. Change those and send them again, not the boards. The files of the [first](https://www.figma.com/design/WVbTsHoxl8mGObhWmcCx8Y) and [second round](https://www.figma.com/design/DG1GHdfvorn2GUohGY1xep) are empty.
