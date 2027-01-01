/** The colours of a circle's parts, in the order they're given out. More than five can't be told apart by everyone. */
export const circleColours = [1, 2, 3, 4, 5].map((number) => `var(--chart-${number})`)

/** What the parts without a colour of their own share */
export const restColour = 'var(--chart-rest)'
