import { ArrowRight } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { Post } from '@/api/social'
import { useFormat } from '@/lib/format'
import { Ring, type Part } from './Ring'

const quiet = 'var(--track)'

/** The instrument in the main colour. The rest is quiet, split into its holdings when the author shows them. */
const partsOf = ({ instrumentId, split }: Post, percent: string | null, moment: 'percentBefore' | 'percentAfter'): Part[] => {
  const part = (id: string, value: number, colour = quiet) => ({ id, name: '', shortName: '', value, colour })
  const own = Number(percent ?? 0)
  const others = split.filter((share) => share.instrumentId !== instrumentId)
  return [
    part('own', own, 'var(--primary)'),
    ...(others.length
      ? others.map((share) => part(share.instrumentId ?? 'cash', Number(share[moment] ?? 0)))
      : [part('rest', 100 - own)]),
  ].filter(({ value }) => value > 0)
}

/** How much of the account an instrument was before the trade and after it. Only in percent. */
export const TwoRings = ({ post }: { post: Post }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const rings = [
    { label: t('posts.before'), percent: post.percentBefore, moment: 'percentBefore' as const },
    { label: t('posts.after'), percent: post.percentAfter, moment: 'percentAfter' as const },
  ].map((each) => ({ ...each, value: each.percent === null ? '–' : format.share(Number(each.percent) / 100) }))

  return (
    <div className="flex items-center gap-6">
      <p className="sr-only">{t('posts.fromTo', { before: rings[0]!.value, after: rings[1]!.value })}</p>
      {rings.map(({ label, percent, moment, value }, index) => (
        <div key={moment} className="contents" aria-hidden>
          {index > 0 && <ArrowRight className="mb-6 text-muted-foreground" size={18} />}
          <div className="grid justify-items-center gap-1.5">
            <Ring parts={partsOf(post, percent, moment)} size={104} thickness={13} total={null} middle={{ value, label: '' }} />
            <span className="text-sm text-muted-foreground">{label}</span>
          </div>
        </div>
      ))}
    </div>
  )
}
