// Kept in this browser only. Another one can ask again, which costs a press on Skip.
const demoToured = 'demo-toured'

/** The demo is on the same address as the app, so the app can know that its tour was seen to the end. */
export const rememberDemoTour = () => localStorage.setItem(demoToured, 'true')
export const hasSeenDemoTour = () => localStorage.getItem(demoToured) !== null

/** Each user of this browser is introduced once. */
export const rememberIntroduced = (userId: string) => localStorage.setItem(`introduced-${userId}`, 'true')
export const wasIntroduced = (userId: string) => localStorage.getItem(`introduced-${userId}`) !== null
