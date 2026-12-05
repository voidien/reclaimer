import type { EngineInterface, Register } from 'claude-code'

const NAME = 'mcp__answers-export__export_answers'
const LIST = 'mcp__claude-artifacts__db_list'
const GET = 'mcp__claude-artifacts__get_artifact'
const MAX_PAGES = 50
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
const OPEN = /^<untrusted-document-([\w-]+)>$/
const MISSING = `${LIST} is not in this session's tools (claude-artifacts not connected here): use the skill's fallback`

type Block = { type?: string; text?: string }
export type Page = {
  docs: { id: string; data: unknown }[]
  skipped: { id: string; reason: string }[]
  nextCursor: string
  count: number
  /** Why the page cannot be trusted ('' when it can): db_list counted documents, but none could be read. */
  problem: string
}

const DESCRIPTION = [
  "Saves a decisions page's database collection to a folder, one file per document: DIR/<id>.json holds that document's `data`.",
  'Only a one-line count comes back, so the documents (up to 2,600 answers, about 100k tokens) never enter the conversation.',
  'It pages mcp__claude-artifacts__db_list itself.',
  'DIR must be a new or empty absolute folder under /tmp (use one in the scratchpad), so no stale file can read as an answer.',
  'Afterwards run: python3 tools/decision-page/build.py answered PAGE.json DIR',
].join(' ')

const INPUT_SCHEMA = {
  type: 'object',
  properties: {
    slug: { type: 'string', description: "The artifact's UUID, or a claude.ai/artifact/... link." },
    dir: { type: 'string', description: 'Absolute folder under /tmp; new or empty.' },
    collection: { type: 'string', description: 'The db collection (default "answers").' },
    limit: { type: 'integer', minimum: 1, maximum: 1000, description: 'Documents per db_list page (default 1000).' },
  },
  required: ['slug', 'dir'],
}

/** Why a folder may not be written to ('' when it may): an absolute folder under /tmp, no `..`, never inside a `.git`. */
export function checkDir(dir: string): string {
  if (!dir.startsWith('/tmp/') || dir.length < 6) return 'dir must be an absolute folder under /tmp/'
  const parts = dir.split('/')
  if (parts.includes('..')) return 'dir must not contain ..'
  if (parts.includes('.git')) return 'dir must not be inside a .git folder'
  return ''
}

/** Ids are data other people wrote: only a plain file name is written. */
export function safeId(id: string): boolean {
  return /^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$/.test(id)
}

/** An id as the result names it: short and plain, so a skipped id carries no sentence. */
function shown(id: string): string {
  return id.replace(/[^A-Za-z0-9._/?-]/g, '_').slice(0, 24)
}

/**
 * One db_list answer: its summary block ({ count, nextCursor, notice, ... }), then the documents, one JSON per line,
 * between `<untrusted-document-NAME>` and the closing tag with the same name. NAME is the one the summary's notice names,
 * when it names one. Undefined when no summary parses; `problem` is set when the summary counts documents and none were
 * found (a changed format must deny, never read as an empty page).
 */
export function parsePage(blocks: Block[]): Page | undefined {
  const texts = blocks.filter(b => b.type === 'text' && typeof b.text === 'string').map(b => b.text as string)
  let summary: { count?: unknown; nextCursor?: unknown; notice?: unknown } | undefined
  for (const text of texts) {
    const t = text.trim()
    if (!t.startsWith('{')) continue
    for (const candidate of [t, t.split('\n')[0] ?? t]) {
      try {
        const parsed = JSON.parse(candidate)
        if (parsed && typeof parsed === 'object') summary = parsed
      } catch {
        // try the first line, then give up on this block
      }
      if (summary) break
    }
    break
  }
  if (!summary) return undefined
  const named = typeof summary.notice === 'string' ? /untrusted-document-([\w-]+)/.exec(summary.notice)?.[1] : undefined
  const docs: Page['docs'] = []
  const skipped: Page['skipped'] = []
  let closing = ''
  for (const line of texts.join('\n').split('\n')) {
    if (!closing) {
      const open = OPEN.exec(line)
      if (open && (named === undefined || open[1] === named)) closing = `</untrusted-document-${open[1]}>`
      continue
    }
    if (line === closing) break
    if (line.trim() === '') continue
    let doc: { id?: unknown; data?: unknown }
    try {
      doc = JSON.parse(line)
    } catch {
      skipped.push({ id: '?', reason: 'not JSON' })
      continue
    }
    if (!doc || typeof doc !== 'object' || typeof doc.id !== 'string') skipped.push({ id: '?', reason: 'no id' })
    else if (doc.data === undefined) skipped.push({ id: doc.id, reason: 'no data (too large)' })
    else docs.push({ id: doc.id, data: doc.data })
  }
  const read = docs.length + skipped.length
  const count = typeof summary.count === 'number' ? summary.count : read
  let problem = ''
  if (count > 0 && read === 0) {
    problem = closing
      ? `db_list counted ${count} documents but none could be read`
      : `db_list counted ${count} documents but no <untrusted-document-${named ? shown(named) : 'NAME'}> line was found`
    problem += ': its format changed'
  }
  return { docs, skipped, nextCursor: typeof summary.nextCursor === 'string' ? summary.nextCursor : '', count, problem }
}

function textOf(r: any): string {
  if (typeof r.text === 'string') return r.text
  if (Array.isArray(r.result)) return r.result.map((b: Block) => b.text ?? '').join('\n')
  return ''
}

export const register: Register = on => {
  on('session.start', async ($, e, next) => {
    const result = await next(e)
    await $.tool.register({ name: 'export_answers', description: DESCRIPTION, inputSchema: INPUT_SCHEMA, isDeferred: true })

    return result
  })

  on('tool.run', { tool: NAME }, ($, e) =>
    exportAnswers($, e as unknown as Input).catch(error => ({ deny: `export_answers failed: ${String(error instanceof Error ? error.message : error).slice(0, 200)}` })),
  )
}

type Input = { slug?: unknown; dir?: unknown; collection?: unknown; limit?: unknown }

async function exportAnswers($: EngineInterface, input: Input): Promise<{ result: string } | { deny: string }> {
  const dir = typeof input.dir === 'string' ? input.dir.replace(/\/+$/, '') : ''
  const collection = typeof input.collection === 'string' && input.collection ? input.collection : 'answers'
  const limit = typeof input.limit === 'number' && input.limit >= 1 ? Math.min(Math.floor(input.limit), 1000) : 1000
  const call = (args: Record<string, unknown>): Promise<any> => $.tool.call(args as never) as Promise<any>

  const bad = checkDir(dir)
  if (bad) return { deny: bad }
  if (typeof input.slug !== 'string' || !input.slug) return { deny: 'slug is required: the artifact\'s UUID or its claude.ai/artifact/... link' }
  try {
    if (await $.fs.exists(dir) && (await $.fs.list(dir)).length > 0) {
      return { deny: 'pick a new or empty folder: stale <id>.json files would read as answers' }
    }
  } catch {
    return { deny: `${dir} is not a folder that can be listed: pick a new or empty folder` }
  }

  let slug = input.slug.trim()
  if (!UUID.test(slug)) {
    let found = ''
    try {
      const r = await call({ tool: GET, slug })
      if ('deny' in r) return { deny: r.deny }
      const first = (Array.isArray(r.result) ? r.result : [{ type: 'text', text: r.text }]).find((b: Block) => b.type === 'text' && b.text?.trim().startsWith('{'))
      const parsed = first ? JSON.parse(first.text) : undefined
      if (parsed && typeof parsed.slug === 'string') found = parsed.slug
    } catch {
      // no slug found: denied below
    }
    if (!found) return { deny: `could not find the artifact's slug from ${shown(slug)}: pass its UUID` }
    slug = found
  }

  let written = 0
  let listed = 0
  let pages = 0
  let cursor = ''
  let capped = false
  const skipped: { id: string; reason: string }[] = []
  const seen = new Set<string>()
  while (true) {
    if (pages >= MAX_PAGES) {
      capped = true
      break
    }
    let r: any
    try {
      r = await call({ tool: LIST, slug, collection, limit, ...(cursor ? { cursor } : {}) })
    } catch {
      return { deny: MISSING }
    }
    if ('deny' in r) return { deny: r.deny }
    if (r.result?.isError || r.isError) return { deny: textOf(r).slice(0, 300) || `${LIST} failed` }
    pages += 1
    const page = parsePage(Array.isArray(r.result) ? r.result : [{ type: 'text', text: r.text }])
    if (!page) return { deny: `could not read page ${pages} of db_list; ${written} documents were written before it` }
    if (page.problem) return { deny: `page ${pages}: ${page.problem}; ${written} documents were written before it` }
    listed += page.count
    for (const doc of page.docs) {
      if (!safeId(doc.id)) skipped.push({ id: shown(doc.id), reason: 'not a plain file name' })
      else if (seen.has(doc.id)) skipped.push({ id: shown(doc.id), reason: 'repeated' })
      else {
        seen.add(doc.id)
        await $.fs.write(`${dir}/${doc.id}.json`, JSON.stringify(doc.data) + '\n')
        written += 1
      }
    }
    for (const s of page.skipped) skipped.push({ id: shown(s.id), reason: s.reason })
    if (!page.nextCursor || page.docs.length + page.skipped.length === 0) break
    cursor = page.nextCursor
  }

  const list = skipped.slice(0, 10).map(s => `${s.id} (${s.reason})`).join(', ')
  const read = written + skipped.length
  return {
    result:
      `Saved ${written} of ${listed} listed documents of "${shown(collection)}" (artifact ${slug}) to ${dir} as <id>.json in ${pages} pages` +
      (read !== listed ? `; MISMATCH: db_list counted ${listed} but ${read} were read, so check before trusting the folder` : '') +
      (capped ? `; stopped at the ${MAX_PAGES}-page cap, more remain` : '') +
      (skipped.length ? `; skipped ${skipped.length}: ${list}` : '') +
      `. Next: python3 tools/decision-page/build.py answered PAGE.json ${dir}`,
  }
}
