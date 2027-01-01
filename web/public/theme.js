// Runs before the page is drawn, so it never flashes in the wrong colours. The app chooses them in src/lib/colours.ts
// and leaves the last one shown in "palette". "theme" is what the app kept before there were palettes.
const shown =
  localStorage.getItem('palette') ??
  { light: 'day', dark: 'dusk' }[localStorage.getItem('theme')] ??
  (matchMedia('(prefers-color-scheme: light)').matches ? 'day' : 'dusk')
document.documentElement.dataset.palette = shown
document.documentElement.dataset.theme = shown === 'day' ? 'light' : 'dark'
