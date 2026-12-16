// Runs before the page is drawn, so it never flashes in the wrong theme. The app changes the theme in src/lib/theme.ts.
document.documentElement.dataset.theme =
  localStorage.getItem('theme') ?? (matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark')
