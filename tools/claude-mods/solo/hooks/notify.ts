import type { EngineInterface } from 'claude-code'

type Engine = EngineInterface

/** A button on an alert: a tap sends `reply` to the session as the person's own words. */
export type Button = { label: string; reply: string }

/** One alert for the person's phone. */
export type Alert = {
  /** The project it is about: its own ntfy topic, or a title prefix. */
  project: string
  title: string
  message: string
  isUrgent?: boolean
  /** ntfy tag names, which it shows as emoji: x, white_check_mark, warning, checkered_flag. */
  tags?: readonly string[]
  /** At most two; shown once replies are set up (the phone mod's setup-ntfy.sh). */
  buttons?: readonly Button[]
}

/**
 * notify.json's ntfy block. `replies`: the phone mod listens on `<topic>-reply`
 * and `<topic>-tap`, so alerts carry Reply and, with `tapToken`, buttons.
 */
export type Ntfy = { server: string; topic: string; token: string; tapToken: string; replies: boolean }

const HOUR = 3_600_000
// How long a button keeps working.
const TAP_HOURS = 24

export async function homeOf($: Engine): Promise<string> {
  return (await $.env.get('HOME').catch(() => undefined)) ?? ''
}

/** The folder the mods share replies, buttons and claims in. */
export function phoneDir(home: string): string {
  return `${home}/.claude/mods/.phone`
}

// ~/.claude/mods/notify.json:
//   { "ntfy": { "server": "https://ntfy.example", "topic": "{project}", "token"?: "tk_…",
//               "tapToken"?: "tk_…", "replies"?: true } }
// `{project}` in the topic is the project's name, so each project has its own
// topic; a topic without it takes every project's alerts.
export async function ntfyOf($: Engine): Promise<Ntfy | null> {
  const home = await homeOf($)
  if (home === '') return null
  const text = await $.fs.read(`${home}/.claude/mods/notify.json`).catch(() => null)
  if (typeof text !== 'string') return null
  try {
    const { ntfy } = JSON.parse(text) as { ntfy?: { server?: unknown; topic?: unknown; token?: unknown; tapToken?: unknown; replies?: unknown } }
    if (ntfy === undefined || ntfy === null) return null
    const topic = typeof ntfy.topic === 'string' ? ntfy.topic : '{project}'
    if (!/^[\w{}-]{1,64}$/.test(topic)) return null
    const server = typeof ntfy.server === 'string' && /^https?:\/\//.test(ntfy.server) ? ntfy.server.replace(/\/+$/, '') : 'https://ntfy.sh'

    return {
      server,
      topic,
      token: typeof ntfy.token === 'string' ? ntfy.token : '',
      tapToken: typeof ntfy.tapToken === 'string' ? ntfy.tapToken : '',
      replies: ntfy.replies === true,
    }
  } catch {
    return null
  }
}

/** A project name as an ntfy topic: letters, digits, _ and - only. */
export function topicName(project: string): string {
  return project.replace(/[^\w-]/g, '-').slice(0, 64) || 'claude'
}

/** The topic a project's alerts go to; its replies are `<it>-reply`, its taps `<it>-tap`. */
export function topicFor(ntfy: Ntfy, project: string): string {
  return ntfy.topic.replace('{project}', topicName(project))
}

// The project a session works in: its folder's name, or for a git worktree
// (reclaimer-main) the main checkout's (reclaimer).
export async function projectName($: Engine): Promise<string> {
  const root = await $.session.root().catch(() => '')
  if (root === '') return ''
  const gitFile = await $.fs.read(`${root}/.git`).catch(() => null)
  const main = typeof gitFile === 'string' ? /gitdir:\s*(\S+?)\/\.git\/worktrees\//.exec(gitFile)?.[1] : undefined

  return (main ?? root).split('/').filter(part => part !== '').pop() ?? ''
}

// JSON with every non-ASCII character escaped, so it can ride in a header.
function asciiJson(value: unknown): string {
  return JSON.stringify(value).replace(/[\u007f-￿]/g, c => `\\u${c.charCodeAt(0).toString(16).padStart(4, '0')}`)
}

// An alert's action buttons: one per Button, posting a one-use code to
// `<topic>-tap` with the buttons' token (which can post taps and nothing
// else; the phone mod takes a code once, within a day, for this topic), then
// Reply, which opens `<topic>-reply` in ntfy's web app to type an answer.
async function actionsFor($: Engine, ntfy: Ntfy, topic: string, buttons: readonly Button[]): Promise<Record<string, unknown>[]> {
  if (!ntfy.replies) return []
  const actions: Record<string, unknown>[] = []
  const home = await homeOf($)
  if (ntfy.tapToken !== '' && home !== '') {
    const expires = (await $.clock.now()) + TAP_HOURS * HOUR
    for (const button of buttons.slice(0, 2)) {
      const code = crypto.randomUUID()
      const saved = await $.fs
        .write(`${phoneDir(home)}/taps/${code}.json`, JSON.stringify({ topic, label: button.label, reply: button.reply, expires }))
        .then(() => true, () => false)
      if (!saved) continue
      actions.push({
        action: 'http',
        label: button.label.slice(0, 40),
        url: `${ntfy.server}/${topic}-tap`,
        method: 'POST',
        headers: { Authorization: `Bearer ${ntfy.tapToken}` },
        body: code,
        clear: true,
      })
    }
  }
  actions.push({ action: 'view', label: 'Reply', url: `${ntfy.server}/${topic}-reply` })

  return actions
}

// Sends the alert through ntfy when notify.json names a server, else through
// Claude Code's own push. Answers how it went, for a log line.
export async function alert($: Engine, sent: Alert): Promise<string> {
  const ntfy = await ntfyOf($)
  const prefixed = sent.project === '' ? sent.title : `[${sent.project}] ${sent.title}`
  if (ntfy !== null) {
    const isPerProject = ntfy.topic.includes('{project}')
    const topic = topicFor(ntfy, sent.project)
    const query = new URLSearchParams({ title: (isPerProject ? sent.title : prefixed).slice(0, 200), priority: sent.isUrgent === true ? 'high' : 'default' })
    if (sent.tags !== undefined && sent.tags.length > 0) query.set('tags', sent.tags.join(','))
    const headers: Record<string, string> = ntfy.token === '' ? {} : { Authorization: `Bearer ${ntfy.token}` }
    const actions = await actionsFor($, ntfy, topic, sent.buttons ?? []).catch(() => [])
    if (actions.length > 0) headers.Actions = asciiJson(actions)
    const response = await $.http
      .fetch(`${ntfy.server}/${topic}?${query.toString()}`, { method: 'POST', headers, body: sent.message.slice(0, 3_000) || sent.title })
      .catch(() => null)
    if (response?.ok === true) return 'ntfy'
    $.ui.log(`${$.plugin.name}: ntfy did not take the alert (${response === null ? 'no answer' : `HTTP ${response.status}`}); trying Claude's push`, { to: 'debug' })
  }
  const pushed = await $.tool
    .call({ tool: 'PushNotification', message: `${prefixed}: ${sent.message}`.slice(0, 190) })
    .catch((error: unknown) => ({ deny: String(error) }))

  return pushed.deny === undefined ? 'push' : `not sent: ${pushed.deny}`
}
