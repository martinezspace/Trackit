import type { ReactNode } from 'react'
import { Dialog, DialogContent } from '@/components/ui/dialog'

type Props = {
  /** Put a DialogTitle inside, so that screen readers can say what opened */
  children: ReactNode
  onClose: () => void
}

/** Details next to the page they belong to. On a phone they come up from the bottom. */
export const SidePanel = ({ children, onClose }: Props) => (
  <Dialog open onOpenChange={(open) => !open && onClose()}>
    <DialogContent className="flex flex-col desktop:inset-y-0 desktop:top-0 desktop:right-0 desktop:left-auto desktop:h-dvh desktop:max-h-none desktop:w-[440px] desktop:translate-x-0 desktop:translate-y-0 desktop:rounded-none desktop:border-0 desktop:border-l desktop:data-open:slide-in-from-right-8 desktop:data-open:slide-in-from-bottom-0">
      {children}
    </DialogContent>
  </Dialog>
)
