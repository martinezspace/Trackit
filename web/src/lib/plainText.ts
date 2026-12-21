/** Markdown as one line of plain words, for a short look at what someone wrote inside a link, where links can't be */
export const plainText = (markdown: string) =>
  markdown
    .replace(/\[([^\]]+)\]\(https?:\/\/[^\s)]+\)/g, '$1')
    .replace(/^\s*(?:[-*]|\d+[.)])\s+/gm, '')
    .replace(/\*\*([^*]+)\*\*/g, '$1')
    .replace(/(^|\W)[_*]([^_*]+)[_*](?=\W|$)/g, '$1$2')
    .replace(/\s+/g, ' ')
    .trim()
