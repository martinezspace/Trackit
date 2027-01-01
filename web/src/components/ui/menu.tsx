import { Menu as MenuPrimitive } from '@base-ui/react/menu'
import type { ReactElement, ReactNode } from 'react'

type MenuProps = {
  /** The button that opens it */
  trigger: ReactElement
  children: ReactNode
}

/** A few less common things to do, behind a button */
export const Menu = ({ trigger, children }: MenuProps) => (
  <MenuPrimitive.Root>
    <MenuPrimitive.Trigger render={trigger} />
    <MenuPrimitive.Portal>
      <MenuPrimitive.Positioner className="isolate z-50" align="end" sideOffset={6}>
        <MenuPrimitive.Popup className="grid min-w-56 rounded-xl border border-edge bg-popover p-1.5 text-popover-foreground shadow-2xl outline-hidden duration-100 data-open:animate-in data-open:fade-in-0 data-open:zoom-in-95">
          {children}
        </MenuPrimitive.Popup>
      </MenuPrimitive.Positioner>
    </MenuPrimitive.Portal>
  </MenuPrimitive.Root>
)

const row =
  'flex min-h-11 cursor-pointer items-center gap-2.5 rounded-lg px-3 text-left font-medium outline-hidden select-none data-disabled:opacity-50 data-highlighted:bg-accent desktop:min-h-10 [&_svg]:size-4.25 [&_svg]:shrink-0'

type ItemProps = {
  onClick?: () => void
  /** A link instead of something to press */
  link?: ReactElement
  disabled?: boolean
  children: ReactNode
}

export const MenuItem = ({ onClick, link, disabled, children }: ItemProps) => (
  <MenuPrimitive.Item className={row} render={link} onClick={onClick} disabled={disabled}>
    {children}
  </MenuPrimitive.Item>
)
