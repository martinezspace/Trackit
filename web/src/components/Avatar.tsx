const colours = [
  "var(--chart-1)",
  "var(--chart-2)",
  "var(--chart-3)",
  "var(--chart-4)",
  "var(--chart-5)",
  "var(--chart-6)",
];

/** The first letter of a person's name on a colour that stays theirs, as long as there are no pictures */
export const Avatar = ({
  name,
  handle,
  size = "md",
}: {
  name: string;
  handle: string;
  size?: "md" | "lg";
}) => {
  const colour =
    colours[
      [...handle].reduce((sum, letter) => sum + letter.charCodeAt(0), 0) %
        colours.length
    ];
  return (
    <span
      className={`grid shrink-0 place-items-center rounded-full font-semibold text-white ${size === "lg" ? "size-16 text-3xl desktop:size-20 desktop:text-4xl" : "size-9 text-base"}`}
      style={{ background: colour }}
      aria-hidden
    >
      {name.trim().charAt(0).toUpperCase() || "?"}
    </span>
  );
};
