type Props = {
  /** What it turns on, for screen readers when there's no visible label tied to it */
  label: string;
  checked: boolean;
  onChange: (checked: boolean) => void;
  disabled?: boolean;
};

/** On or off, saved as soon as it's flipped. 44 px to tap on a phone. */
export const Switch = ({ label, checked, onChange, disabled }: Props) => (
  <button
    type="button"
    role="switch"
    aria-checked={checked}
    aria-label={label}
    disabled={disabled}
    onClick={() => onChange(!checked)}
    className="group grid min-h-11 min-w-11 shrink-0 place-items-center rounded-full disabled:opacity-50 desktop:min-h-0"
  >
    <span
      className={`flex h-6 w-11 items-center rounded-full p-0.5 transition-colors ${checked ? "bg-primary" : "bg-muted-foreground/40"}`}
    >
      <span
        className={`size-5 rounded-full bg-background shadow transition-transform ${checked ? "translate-x-5" : "translate-x-0"}`}
        aria-hidden
      />
    </span>
  </button>
);
