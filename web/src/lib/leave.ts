/** Goes to another site, such as the user's bank. Tests replace it, because jsdom can't leave. */
export const leaveFor = (url: string) => window.location.assign(url)
