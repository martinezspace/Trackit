import { lazy, Suspense, type ComponentProps } from 'react'

// The chart library is bigger than the rest of a page, so the numbers don't wait for it
const Chart = lazy(() => import('./ValueChart').then(({ ValueChart }) => ({ default: ValueChart })))

const height = 'h-50 desktop:h-70'

/** ValueChart, with its place kept free while it loads. Nothing when there's no line to draw. */
export const LazyValueChart = ({ className = height, ...props }: ComponentProps<typeof Chart>) =>
  props.days.length > 1 && props.days.some(({ value }) => value !== null) ? (
    <Suspense fallback={<div className={className} />}>
      <Chart className={className} {...props} />
    </Suspense>
  ) : null
