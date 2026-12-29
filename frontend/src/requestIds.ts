/*
 * A write whose response was lost may still have been applied. Its requestId is kept, against what
 * was sent, until the server confirms it, so sending the same thing again (even after a reload)
 * cannot apply it twice. Lasts as long as the browser tab.
 */
const key = (scope: string) => `unconfirmed:${scope}`

const read = (scope: string): Record<string, string> => JSON.parse(sessionStorage.getItem(key(scope)) ?? '{}')

const write = (scope: string, ids: Record<string, string>) => sessionStorage.setItem(key(scope), JSON.stringify(ids))

export function requestIdFor(scope: string, content: unknown[]): string {
  const ids = read(scope)
  const sent = JSON.stringify(content)
  if (!ids[sent]) write(scope, { ...ids, [sent]: crypto.randomUUID() })
  return read(scope)[sent]
}

/** Call once the server has answered for this content, so a later identical write is a new one. */
export function settle(scope: string, content: unknown[]) {
  const ids = read(scope)
  delete ids[JSON.stringify(content)]
  write(scope, ids)
}
