import type { VariantProps } from 'class-variance-authority'
import { cn } from 'cn'
import { Link, type LinkProps } from 'react-router'
import { buttonVariants } from '@/components/ui/button'

type Props = LinkProps & Pick<VariantProps<typeof buttonVariants>, 'variant'> & { className?: string }

/** A link that looks like a button. */
export const ButtonLink = ({ variant, className, ...link }: Props) => {
  // cn lets the variant's classes win over the ones every button has
  return <Link className={cn(buttonVariants({ variant }), className)} {...link} />
}
