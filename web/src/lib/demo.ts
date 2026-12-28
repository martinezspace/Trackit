/** Where the demo is. Everything under it is the whole app with made-up data, and nothing there reaches the server. */
export const demoAddress = '/demo'

export const isDemo = () => window.location.pathname === demoAddress || window.location.pathname.startsWith(`${demoAddress}/`)
