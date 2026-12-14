# Design brief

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

Pages: directions, tokens, components, web screens, phone previews. Components use variables for both themes and match the names used in code.
