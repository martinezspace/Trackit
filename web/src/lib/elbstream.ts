/** Where the browser finds the logo of a listed company. Free with a visible link to them, and they aren't to be stored. */
export const elbstreamLogo = (symbol: string) => `https://api.elbstream.com/logos/symbol/${symbol}?format=png&size=128`
