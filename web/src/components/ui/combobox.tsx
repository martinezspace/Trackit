import { Combobox as ComboboxPrimitive } from "@base-ui/react/combobox"
import { cn } from "cn"

import { Input } from "@/components/ui/input"

const Combobox = ComboboxPrimitive.Root

function ComboboxInput({ ...props }: ComboboxPrimitive.Input.Props) {
  return (
    <ComboboxPrimitive.Input
      data-slot="combobox-input"
      render={<Input />}
      {...props}
    />
  )
}

function ComboboxContent({
  className,
  align = "start",
  children,
  ...props
}: ComboboxPrimitive.Popup.Props &
  Pick<ComboboxPrimitive.Positioner.Props, "align">) {
  return (
    <ComboboxPrimitive.Portal>
      <ComboboxPrimitive.Positioner
        align={align}
        sideOffset={4}
        className="isolate z-50"
      >
        <ComboboxPrimitive.Popup
          data-slot="combobox-content"
          className={cn(
            "max-h-[min(var(--available-height),20rem)] w-max max-w-[max(var(--anchor-width),16rem)] min-w-(--anchor-width) origin-(--transform-origin) overflow-y-auto overscroll-contain rounded-xl border bg-popover p-1 text-popover-foreground shadow-2xl outline-hidden duration-100 data-open:animate-in data-open:fade-in-0 data-closed:animate-out data-closed:fade-out-0",
            className
          )}
          {...props}
        >
          {children}
        </ComboboxPrimitive.Popup>
      </ComboboxPrimitive.Positioner>
    </ComboboxPrimitive.Portal>
  )
}

function ComboboxStatus({ className, ...props }: ComboboxPrimitive.Status.Props) {
  return (
    <ComboboxPrimitive.Status
      data-slot="combobox-status"
      className={cn(
        "px-3 py-2.5 text-sm text-muted-foreground empty:hidden",
        className
      )}
      {...props}
    />
  )
}

const ComboboxList = ComboboxPrimitive.List

function ComboboxItem({ className, ...props }: ComboboxPrimitive.Item.Props) {
  return (
    <ComboboxPrimitive.Item
      data-slot="combobox-item"
      className={cn(
        "flex min-h-11 cursor-default flex-col justify-center rounded-lg px-3 py-1.5 outline-hidden select-none data-highlighted:bg-accent data-highlighted:text-accent-foreground",
        className
      )}
      {...props}
    />
  )
}

export {
  Combobox,
  ComboboxContent,
  ComboboxInput,
  ComboboxItem,
  ComboboxList,
  ComboboxStatus,
}
