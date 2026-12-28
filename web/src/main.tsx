import '@fontsource-variable/albert-sans'
import { QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { answerWith } from './api/client'
import { createQueryClient } from './api/queryClient'
import { routes } from './app/routes'
import './i18n'
import { demoAddress, isDemo } from './lib/demo'
import './styles/global.css'

// The demo's made-up data is loaded only for the demo
if (isDemo()) answerWith((await import('./demo/backend')).answer)

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={createBrowserRouter(routes, { basename: isDemo() ? demoAddress : '/' })} />
    </QueryClientProvider>
  </StrictMode>,
)
