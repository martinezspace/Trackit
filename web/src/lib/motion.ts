/** Someone who asked their device for less movement gets everything in its place at once. */
export const wantsLessMotion = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches
