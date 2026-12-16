import { useId, type ReactNode } from 'react'

type Props = {
  label: string
  hint?: string
  /** Gets the ids that connect the label and the hint to the input */
  children: (ids: { id: string; 'aria-describedby'?: string }) => ReactNode
}

export const Field = ({ label, hint, children }: Props) => {
  const id = useId()
  const hintId = `${id}-hint`
  return (
    <div className="grid content-start gap-1.5">
      <label className="text-sm font-semibold" htmlFor={id}>
        {label}
      </label>
      {children({ id, 'aria-describedby': hint ? hintId : undefined })}
      {hint && (
        <p id={hintId} className="text-sm text-muted-foreground">
          {hint}
        </p>
      )}
    </div>
  )
}
