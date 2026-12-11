import type { EngineInterface, PluginOptions, Register } from 'claude-code'

import { alert, projectName } from './notify'
import type { Button } from './notify'

type Engine = EngineInterface
// briefing: the owner is still here and Claude asks its questions; the clock starts after.
type Phase = 'briefing' | 'on' | 'wrapping'
type Run = {
  startedAt: number
  endsAt: number
  phase: Phase
  /** When the wrap-up prompt was queued (0: not yet). */
  wrapAt: number
  /** Questions Claude was told to write down instead of asking. */
  deferred: number
  /** Times Claude was told to carry on when it stopped. */
  kept: number
  /** Times the stretch went on in a fresh conversation from a handoff. */
  refreshed: number
  /** The length asked for: in a briefing the clock has not started yet. */
  span: number
  /** When a fresh start was asked of the handoff mod and has not come yet (0: none).
   * Stored, not in module memory, so a reload of this mod mid-way does not lose it. */
  refreshAt: number
  /** Away-work the owner opted in to for tonight: how long a stretch follows this one when it ends (0: none). Used once. */
  tonight: number
  /** This stretch is that away-work. */
  isAway: boolean
}
type Settings = {
  deferTo: string
  keepGoing: boolean
  useWaits: boolean
  autoArm: boolean
  reminderMs: number
  freshAtTokens: number
  briefFirst: boolean
  awayMs: number
  awayTask: string
}

const MINUTE = 60_000
const HOUR = 60 * MINUTE
const MIN_SPAN = 10 * MINUTE
const MAX_SPAN = 24 * HOUR
// Below this much time left, Claude may stop without being told to go on.
const STOP_FLOOR = 5 * MINUTE
// After the owner writes or answers, they count as here this long.
const PRESENT_MS = 10 * MINUTE
// Stops in a row with no real work before Claude is let stop.
const IDLE_STOPS = 2
// Nudges per rolling hour before Claude is let stop anyway.
const MAX_NUDGES_PER_HOUR = 6
// Nudges to use a background job's wait, counted apart from the carry-on ones.
const MAX_WAIT_NUDGES_PER_HOUR = 12
// A briefing with no answer this long: the owner has gone, and the stretch starts.
const BRIEF_MAX_MS = 20 * MINUTE
// Tools that ask the owner: a briefing goes on through them.
const ASKING = new Set(['AskUserQuestion', 'mcp__phone__send'])
// Tools that change files: using one ends a briefing. Shell commands and
// subagents do not, as they are how Claude reads the project first.
const CHANGING = new Set(['Write', 'Edit', 'MultiEdit', 'NotebookEdit'])
// A fresh start that has not come this long after it was asked for did not happen.
const REFRESH_WAIT_MS = 12 * MINUTE
// After one that did not happen, none is tried for this long (30 minutes until
// the owner's answer of 2026-11-16).
const REFRESH_PAUSE_MS = 10 * MINUTE
// Past the size, at most this share of the model's window.
const WINDOW_SHARE = 0.6
// A stored stretch this long past its end, or a wrap-up this old, is stale.
const STALE_MS = 10 * MINUTE
const STALE_WRAP_MS = 2 * HOUR
// The words every wrap-up prompt carries, so its turn can be told apart.
const WRAP_MARK = 'The unattended stretch (/solo,'

// The module's own memory; a reload starts it over, which only means one
// more reminder or nudge than otherwise.
let cache: { id: string; run: Run | null } | null = null
let lastId = ''
let toolsSinceStop = 0
let idleStops = 0
let nudges: number[] = []
// The running jobs a turn was last told to work beside, and when such nudges came.
let waitNudgedFor = ''
let waitNudges: number[] = []
// Background jobs seen at a stop in this conversation, and those seen before
// its /clear: a job an earlier conversation left running is not this one's to
// wait on or work beside (owner, 2026-11-16).
let jobsSeen = new Set<string>()
let jobsInherited = new Set<string>()
let lastNoteAt = 0
// Until when Claude may ask the owner questions, and may stop without a nudge.
let questionsUntil = 0
let stopFreeUntil = 0
// The owner wrote and the turn answering them is still running.
let isAnswering = false
let wrapTurnId = ''
let isEndNoted = false
// The context size Claude was last asked to end its turn at, when the size was
// last read, and no new fresh start tried before.
// The briefing's instructions have reached Claude, and the owner has answered.
let isBriefed = false
let isBriefAnswered = false
let askedAtTokens = 0
let lastSizeAt = 0
let refreshPausedUntil = 0

const AWAY_TASK =
  "work by the project's away-work rules (its away-work skill or document): only work that is already answered or listed there, nothing new, and stop early when those rules say to."
// The owner's opt-in for one night, in their own words: "go on tonight".
const TONIGHT = /\bgo(?:es|ing)? on tonight\b/i

export function optsInTonight(message: string): boolean {
  const found = TONIGHT.exec(message)

  return found !== null && !NEGATED.test(message.slice(0, found.index).toLowerCase())
}

function settingsFrom(options: PluginOptions): Settings {
  const minutes = typeof options.reminderMinutes === 'number' && options.reminderMinutes >= 0 ? options.reminderMinutes : 20

  return {
    deferTo:
      typeof options.deferTo === 'string' && options.deferTo.trim() !== ''
        ? options.deferTo.trim()
        : "the project's own list of decisions waiting on the owner (for example \"Decisions pending\" in PROGRESS.md), or .claude/solo-questions.md if it has none",
    keepGoing: options.keepGoing !== false,
    useWaits: options.useWaits !== false,
    autoArm: options.autoArm !== false,
    reminderMs: minutes * MINUTE,
    freshAtTokens: typeof options.freshAtTokens === 'number' && options.freshAtTokens >= 0 ? Math.floor(options.freshAtTokens) : 200_000,
    briefFirst: options.briefFirst !== false,
    awayMs: Math.min(typeof options.awayHours === 'number' && options.awayHours > 0 ? options.awayHours * HOUR : 4 * HOUR, MAX_SPAN),
    awayTask: typeof options.awayTask === 'string' && options.awayTask.trim() !== '' ? options.awayTask.trim() : AWAY_TASK,
  }
}

export function span(ms: number): string {
  if (ms < MINUTE) return 'under a minute'
  const minutes = Math.round(ms / MINUTE)
  if (minutes < 60) return `${minutes}m`
  const rest = minutes % 60

  return rest === 0 ? `${Math.floor(minutes / 60)}h` : `${Math.floor(minutes / 60)}h${String(rest).padStart(2, '0')}m`
}

// "8h", "90m", "2h30m", "1.5h", "8" (hours), "8 hours".
export function parseSpan(word: string): number | null {
  const text = word.trim().toLowerCase().replace(/\s+/g, '')
  if (/^\d+(\.\d+)?$/.test(text)) return Number(text) * HOUR
  const found = /^(?:(\d+(?:\.\d+)?)(?:h|hr|hrs|hour|hours))?(?:(\d+(?:\.\d+)?)(?:m|min|mins|minute|minutes))?$/.exec(text)
  if (found === null || (found[1] === undefined && found[2] === undefined)) return null

  return Number(found[1] ?? 0) * HOUR + Number(found[2] ?? 0) * MINUTE
}

// Buttons on solo's alerts: each sends its reply as the person's message, in
// the words spanIn and endsStretch read (once replies are set up).
const OVER_BUTTONS: readonly Button[] = [{ label: '2 more hours', reply: 'Keep going autonomously for another 2 hours, no questions.' }]
// Words that start a stretch with no briefing first.
const NO_BRIEF = /\b(?:no|without)\s+questions\b|\bdon'?t ask\b|\bno briefing\b/i
const STOPPED_BUTTONS: readonly Button[] = [
  { label: 'Keep going', reply: 'Keep going.' },
  { label: 'End the stretch', reply: 'End the autonomous run now: finish or park what you are doing and write the report.' },
]
const ALONE = String.raw`\b(?:autonomous(?:ly)?|unattended|on your own|without (?:me|interrupting))\b`
const NEGATED = /\b(?:don'?t|do not|never|no need to|not)\b[^.!?\n]{0,12}$/

// The stretch a message asks for, as "go autonomous for 8 hours", "work for
// 1-3 hours autonomously" (the longer end) or "unattended for 12 plus hours"
// put it; null for anything else, a question, or "don't go autonomous…".
export function spanIn(message: string): number | null {
  const text = message.toLowerCase()
  if (/\?\s*$/.test(text.trim())) return null
  const count = String.raw`(\d+(?:\.\d+)?)(?:\s*(?:-|to)\s*(\d+(?:\.\d+)?))?(?:\s*(?:\+|plus|or so|or more))?`
  const unit = String.raw`(hours?|hrs?|h|minutes?|mins?|m)\b`
  const patterns = [new RegExp(String.raw`${ALONE}[^.!?\n]{0,40}?\b${count}\s*${unit}`), new RegExp(String.raw`\b${count}\s*${unit}[^.!?\n]{0,30}?${ALONE}`)]
  for (const pattern of patterns) {
    const found = pattern.exec(text)
    if (found === null || NEGATED.test(text.slice(Math.max(0, found.index - 30), found.index))) continue
    const amount = Number(found[2] ?? found[1])
    const ms = amount * ((found[3] ?? 'h').startsWith('h') ? HOUR : MINUTE)
    if (ms >= MIN_SPAN) return Math.min(ms, MAX_SPAN)
  }

  return null
}

// "Stop the autonomous activity after this PR", "end the unattended run",
// "stop working on your own": a stop that governs the stretch itself, not
// "keep going on your own, don't stop" or "the probe should stop at walls".
export function endsStretch(message: string): boolean {
  const text = message.toLowerCase()
  const found =
    /\b(?:stop|end|pause|cancel|quit)\s+(?:the\s+|your\s+|this\s+|all\s+(?:the\s+)?)?(?:autonomous|unattended|solo)\s+(?:run|activity|stretch|mode|session|work|working|stuff)\b|\b(?:stop|quit)\s+(?:working|going)\s+(?:autonomously|unattended|on your own)\b/.exec(
      text,
    )

  return found !== null && !/\b(?:don'?t|do not|never|no need to|not)\s*$/.test(text.slice(Math.max(0, found.index - 14), found.index))
}

function isRun(value: unknown): value is Run {
  return typeof value === 'object' && value !== null && typeof (value as Run).endsAt === 'number' && typeof (value as Run).startedAt === 'number'
}

function asRun(value: Run): Run {
  return {
    startedAt: value.startedAt,
    endsAt: value.endsAt,
    phase: value.phase === 'wrapping' ? 'wrapping' : value.phase === 'briefing' ? 'briefing' : 'on',
    wrapAt: typeof value.wrapAt === 'number' ? value.wrapAt : 0,
    deferred: typeof value.deferred === 'number' ? value.deferred : 0,
    kept: typeof value.kept === 'number' ? value.kept : 0,
    refreshed: typeof value.refreshed === 'number' ? value.refreshed : 0,
    span: typeof value.span === 'number' ? value.span : value.endsAt - value.startedAt,
    refreshAt: typeof value.refreshAt === 'number' ? value.refreshAt : 0,
    tonight: typeof value.tonight === 'number' && value.tonight > 0 ? value.tonight : 0,
    isAway: value.isAway === true,
  }
}

// A stretch belongs to one conversation: stored under its session id, which
// a /clear changes (the stretch moves with it).
async function sessionId($: Engine): Promise<string> {
  const id = await $.session.id()
  lastId = id

  return id
}

async function load($: Engine): Promise<Run | null> {
  const id = await sessionId($)
  if (cache !== null && cache.id === id) return cache.run
  const value = await $.store.get(`run:${id}`)
  const run = isRun(value) ? asRun(value) : null
  cache = { id, run }

  return run
}

async function save($: Engine, run: Run | null): Promise<void> {
  const id = await sessionId($)
  cache = { id, run }
  if (run === null) await $.store.delete(`run:${id}`)
  else await $.store.set(`run:${id}`, run)
}

function isStale(run: Run, now: number): boolean {
  return run.phase === 'wrapping' ? now > run.wrapAt + STALE_WRAP_MS : now > run.endsAt + STALE_MS
}

// At a session's start: drop this conversation's stretch if it ended while
// nobody was running it, and any other conversation's left long ago.
async function prune($: Engine, now: number): Promise<void> {
  const id = await sessionId($)
  for (const key of await $.store.keys()) {
    if (!key.startsWith('run:')) continue
    const value = await $.store.get(key)
    const isMine = key === `run:${id}`
    if (!isRun(value) || (isMine ? isStale(asRun(value), now) : now > value.endsAt + 2 * 24 * HOUR)) await $.store.delete(key)
  }
  cache = null
}

function resetCounters(): void {
  toolsSinceStop = 0
  idleStops = 0
  nudges = []
  waitNudgedFor = ''
  waitNudges = []
  isEndNoted = false
  wrapTurnId = ''
  askedAtTokens = 0
  refreshPausedUntil = 0
}

// How big the conversation is, and the size past which a stretch goes on in a
// fresh one (0: never). It needs the handoff mod's /fresh.
async function sizeOf($: Engine, settings: Settings): Promise<{ tokens: number; limit: number }> {
  if (settings.freshAtTokens <= 0) return { tokens: 0, limit: 0 }
  const usage = await $.session.usage().catch(() => null)
  const window = usage?.context.window ?? 0
  const limit = window > 0 ? Math.min(settings.freshAtTokens, Math.floor(window * WINDOW_SHARE)) : settings.freshAtTokens
  const hasFresh = (await $.command.list().catch(() => [])).some(command => command.name === 'fresh')

  return { tokens: usage?.context.tokens ?? 0, limit: hasFresh ? limit : 0 }
}

// Asks the handoff mod for a fresh conversation that goes straight on from a
// handoff. Should it not come, the minute's tick tells Claude to carry on here,
// and no new try is made for a while.
async function startRefresh($: Engine, run: Run, tokens: number): Promise<void> {
  askedAtTokens = 0
  await save($, { ...run, refreshed: run.refreshed + 1, refreshAt: await $.clock.now() })
  $.ui.toast(`Context at ${Math.round(tokens / 1_000)}k: the stretch goes on in a fresh conversation from a handoff.`, { timeoutMs: 20_000 })
  $.clock.after(0, () => {
    void $.command.run({ command: 'fresh', args: '--go' }).catch(error => $.ui.log(`solo: /fresh --go failed (${String(error)})`, { to: 'debug' }))
  })
}

// A new stretch: with a briefing first, the clock starts once Claude has
// asked what it needs and begins (go).
async function arm($: Engine, now: number, ms: number, isBriefing: boolean): Promise<Run> {
  const length = Math.min(ms, MAX_SPAN)
  const run: Run = { startedAt: now, endsAt: now + length, phase: isBriefing ? 'briefing' : 'on', wrapAt: 0, deferred: 0, kept: 0, refreshed: 0, span: length, refreshAt: 0, tonight: 0, isAway: false }
  await save($, run)
  resetCounters()
  isBriefed = false
  isBriefAnswered = false
  lastNoteAt = now
  $.ui.status(isBriefing ? 'solo: briefing' : `solo ${span(run.endsAt - now)} left`)

  return run
}

// The briefing is over: the owner is away from now, for the whole length asked.
async function go($: Engine, run: Run): Promise<Run> {
  const now = await $.clock.now()
  const started: Run = { ...run, phase: 'on', startedAt: now, endsAt: now + run.span }
  await save($, started)
  questionsUntil = 0
  stopFreeUntil = 0
  isAnswering = false
  lastNoteAt = now
  $.ui.status(`solo ${span(run.span)} left`)
  $.ui.toast(`Unattended from now: ${span(run.span)}.`, { timeoutMs: 15_000 })

  return started
}

function briefNote(length: number, settings: Settings): string {
  return `Unattended stretch (/solo) of ${span(length)}, starting after this briefing: the owner is still here, but not for long. Before they go, work out what you will do in the stretch and ask them now, all at once, everything you would otherwise have to guess: scope and priorities, choices that are theirs, anything risky or hard to undo, what to do when blocked. Use AskUserQuestion (up to 4 questions, your recommended option first), or a short numbered list that ends your turn, each with the default you would take. Read what you need first, but change nothing yet. Once they have answered, or if there is nothing to ask, say in one line what you will do and start: from then on they are away, and new questions go in ${settings.deferTo}.`
}

function goNote(left: number, settings: Settings): string {
  return `${note(left, settings)} The briefing is over: the owner is away from now.`
}

function timeoutText(settings: Settings): string {
  return `Unattended stretch (/solo): the owner did not answer within ${span(BRIEF_MAX_MS)} and is away now. Take the defaults you proposed, write each question and its default in ${settings.deferTo}, and start the stretch's work.`
}

function goText(settings: Settings): string {
  return `Unattended stretch (/solo): the owner said go and is away now. For anything they did not answer, take the default you proposed and write it in ${settings.deferTo}; then start the stretch's work.`
}

function note(left: number, settings: Settings): string {
  return `Unattended stretch (/solo): ${span(left)} left. The owner is away, so don't ask them anything or wait on them: for a choice that is theirs, take the safest reversible default, write the question and your default in ${settings.deferTo}, and keep working. Don't stop while useful work remains.`
}

function keepGoing(left: number, settings: Settings): string {
  return `Unattended stretch (/solo): ${span(left)} left and the owner is away. Carry on with the next piece of work, in the order the project's notes give. Questions for the owner go in ${settings.deferTo}. If everything left is blocked on the owner, say so in one line and stop.`
}

function waitNote(left: number, jobs: number): string {
  const what = jobs === 1 ? 'a background job is' : `${jobs} background jobs are`
  return `Unattended stretch (/solo): ${span(left)} left, and ${what} still running; its end will wake you. Don't sit idle on it: start the next piece of work that doesn't need its result, in the order the project's notes give (in another checkout if the job is using this one), and leave anything that must not run beside it until it ends. If everything left needs that result, end your turn now.`
}

function freshEndNote(tokens: number): string {
  return `Unattended stretch (/solo): this conversation is at ${Math.round(tokens / 1_000)}k tokens, which slows every step and blurs what came early. Finish the step you are on (commit it, or note where it stands), then end your turn: the solo mod saves a handoff and the stretch goes on in a fresh conversation from it. Start nothing new first. Background jobs still running are fine: their results reach the fresh conversation.`
}

const FRESH_START_NOTE =
  "This is a fresh conversation the solo mod started from a handoff, to keep the context small: carry on with the stretch's work from it."
// The handoff mod's prompt for a fresh conversation that goes straight on, with
// no recap (/fresh --go, or /fresh with its recapFirst off).
const HANDOFF_GO_PROMPT = 'Continue from the handoff.'
const FRESH_GO_NOTE = "This is a fresh conversation started from a handoff, to go straight on: carry on with the stretch's work from it."

const RESUME_TEXT =
  "The solo mod's fresh start did not happen, so this conversation goes on: carry on with the unattended stretch's work."

const END_NOTE =
  "The unattended stretch (/solo) is over. Finish or safely park the step in hand, start nothing new, then stop: a wrap-up message comes next."

// The project's own check that this machine's mods are current (tools/install-mods.sh --check), when it has one: what the
// check printed when it failed, or null. A stretch does not start on a machine that is behind (the owner, 2026-11-28): the
// rules a mod enforces are only as good as the copy this machine runs. A project without the script, or a check that cannot
// run at all, stops nothing.
async function modsBehind($: Engine): Promise<string | null> {
  const root = await $.session.root().catch(() => '')
  if (root === '') return null
  const ran = await $.process
    .run(['bash', '-c', 'cd "$1" || exit 0; [ -f tools/install-mods.sh ] || exit 0; bash tools/install-mods.sh --check', '_', root], { timeoutMs: 20_000 })
    .catch(() => null)
  if (ran === null || ran.exitCode !== 1) return null

  return ran.stdout.trim() || 'tools/install-mods.sh --check failed.'
}

function behindText(found: string): string {
  return `No stretch started: this machine's mods are behind the project's.\n${found}\nRun tools/install-mods.sh, restart Claude Code, then start the stretch again.`
}

function awayPrompt(run: Run, settings: Settings): string {
  return `The unattended stretch (/solo, ${span(run.endsAt - run.startedAt)}) is over, and the owner opted in to away-work for tonight: ${span(run.tonight)} more, unattended, starting now. First get to a clean stopping point and write the stretch's short report as you would at its end, with the questions waiting on the owner and where they are written down; send its one-line summary to their phone yourself. Then go on: ${settings.awayTask} When this time is up a wrap-up message comes.`
}

function wrapPrompt(run: Run): string {
  return `${WRAP_MARK} ${span(run.endsAt - run.startedAt)}) is over. Get to a good stopping point (finish or park what's in hand, start nothing new) and follow the project's end-of-session rules. Then write the owner a short report: what got done, where things stand, and the questions waiting on them, with where they are written down. Make the report's first line a one-line summary: it goes to their phone.`
}

function statusText(run: Run, now: number): string {
  if (run.phase === 'wrapping') return 'The unattended stretch is over: Claude is wrapping up and will send the report to your phone.'
  if (run.phase === 'briefing') {
    return `Briefing for a ${span(run.span)} stretch: Claude asks its questions now, and the clock starts when it begins working (on its own after ${span(BRIEF_MAX_MS)} without an answer). /solo go starts it now; /solo stop calls it off.`
  }
  const left = run.endsAt - now
  const parts = [`${run.isAway ? "Tonight's away-work" : 'Unattended'}: ${span(left)} left of ${span(run.endsAt - run.startedAt)}.`]
  if (run.tonight > 0) parts.push(`Away-work follows for ${span(run.tonight)} when this ends (you said "go on tonight"); /solo tonight off cancels it.`)
  if (run.deferred > 0) parts.push(`${run.deferred} question${run.deferred === 1 ? '' : 's'} written down instead of asked.`)
  if (run.kept > 0) parts.push(`Told to carry on ${run.kept} time${run.kept === 1 ? '' : 's'}.`)
  if (run.refreshed > 0) parts.push(`Went on in a fresh conversation from a handoff ${run.refreshed} time${run.refreshed === 1 ? '' : 's'}, to keep the context small.`)
  parts.push('/solo +1h adds time; /solo stop ends it.')

  return parts.join(' ')
}

function firstLine(text: string): string {
  const line = text.split('\n').map(part => part.replace(/^[#>*\-\s]+/, '').trim()).find(part => part !== '') ?? ''

  return line.length > 170 ? `${line.slice(0, 169)}…` : line
}

// The start of a report: its first lines, up to about 1,200 characters.
function opening(text: string): string {
  const whole = text.trim()
  const kept = whole.slice(0, 1_200)

  return kept.length < whole.length ? `${kept.replace(/\s+\S*$/, '')}…` : kept
}

// An alert for the phone, under the project's own name.
async function phone($: Engine, title: string, message: string, tag: string, buttons: readonly Button[] = []): Promise<void> {
  const project = await projectName($)
  const how = await alert($, { project, title, message: message === '' ? title : message, tags: [tag], buttons })
  if (how.startsWith('not sent')) $.ui.log(`solo: alert ${how}`, { to: 'debug' })
}

async function tick($: Engine, settings: Settings): Promise<void> {
  const run = await load($)
  if (run === null) {
    $.ui.status(undefined)
    return
  }
  const now = await $.clock.now()
  if (run.phase === 'wrapping' && isStale(run, now)) {
    await save($, null)
    $.ui.status(undefined)
    return
  }
  if (run.phase === 'briefing') {
    if (now - run.startedAt < BRIEF_MAX_MS) {
      $.ui.status('solo: briefing')
      return
    }
    await go($, run)
    await $.prompt.submit({ text: timeoutText(settings) }).catch(() => undefined)
    return
  }
  // A fresh start that has not come: this conversation goes on, with no new try for a while.
  if (run.phase === 'on' && run.refreshAt > 0 && now - run.refreshAt >= REFRESH_WAIT_MS) {
    await save($, { ...run, refreshAt: 0 })
    refreshPausedUntil = now + REFRESH_PAUSE_MS
    await $.prompt.submit({ text: RESUME_TEXT }).catch(() => undefined)
    return
  }
  if (run.phase === 'on' && now >= run.endsAt && run.tonight > 0) {
    // The opt-in is for one night: it is used up here, and the away stretch ends as any other does.
    const away: Run = { ...run, startedAt: now, endsAt: now + run.tonight, span: run.tonight, tonight: 0, isAway: true, wrapAt: 0, refreshAt: 0 }
    await save($, away)
    lastNoteAt = now
    $.ui.status(`solo (away-work) ${span(run.tonight)} left`)
    await $.prompt.submit({ text: awayPrompt(run, settings) }).catch(() => undefined)
    return
  }
  if (run.phase === 'on' && now >= run.endsAt) {
    const wrapping: Run = { ...run, phase: 'wrapping', wrapAt: now }
    await save($, wrapping)
    $.ui.status('solo: wrapping up')
    // Queued: it starts its own turn once any running turn has ended.
    await $.prompt.submit({ text: wrapPrompt(wrapping) }).catch(() => undefined)
    return
  }
  $.ui.status(run.phase === 'wrapping' ? 'solo: wrapping up' : `solo ${span(run.endsAt - now)} left`)
}

// "/solo +3h" (or "/solo+3h") sent as a message, not run as the command: typed while Claude works, it reaches Claude as text.
const EXTEND_TEXT = /^\/solo\s*\+\s*(\S+)$/i

/** Adds `asked` (such as "3h") to the running stretch, as /solo +3h does, and says what came of it. */
async function extend($: Engine, run: Run | null, asked: string, now: number, settings: Settings): Promise<string> {
  const extra = parseSpan(asked)
  if (run === null || run.phase === 'wrapping') return 'No stretch running to extend: /solo 8h starts one.'
  if (extra === null) return 'Say how much to add, like /solo +1h or /solo +30m.'
  if (run.phase === 'briefing') {
    const span2 = Math.min(run.span + extra, MAX_SPAN)
    await save($, { ...run, span: span2, endsAt: run.startedAt + span2 })
    return `The stretch will be ${span(span2)} once it starts.`
  }
  const longer: Run = { ...run, endsAt: Math.min(run.endsAt + extra, now + MAX_SPAN) }
  await save($, longer)
  await tick($, settings)

  return `Unattended for ${span(longer.endsAt - now)} more.`
}

export const register: Register = (on, options) => {
  const settings = settingsFrom(options)
  cache = null

  on('session.start', async ($, e, next) => {
    await $.command.register({
      name: 'solo',
      description: 'Unattended stretch: /solo 8h [what to work on] starts one; /solo shows the time left; +1h adds; stop ends it',
      argumentHint: '[8h [task]|+1h|stop]',
      immediate: true,
    })
    await prune($, await $.clock.now()).catch(() => undefined)
    $.clock.every(MINUTE, () => {
      void tick($, settings).catch(() => undefined)
    })
    void tick($, settings).catch(() => undefined)

    return next(e)
  })

  // A /clear starts a new conversation with a new id: the stretch moves to it.
  on('classic.SessionStart', async ($, e, next) => {
    if (e.source === 'clear') {
      for (const id of jobsSeen) jobsInherited.add(id)
      jobsSeen = new Set()
    }
    if (e.source === 'clear' && lastId !== '' && lastId !== e.session_id) {
      const value = await $.store.get(`run:${lastId}`)
      if (isRun(value)) {
        await $.store.set(`run:${e.session_id}`, value)
        await $.store.delete(`run:${lastId}`)
      }
      cache = null
      lastId = e.session_id
    }

    return next(e)
  }).catch(($, e, next) => next(e))

  on('command.run', { command: 'solo' }, async ($, e) => {
    const args = (e.args ?? '').trim()
    const now = await $.clock.now()
    const run = await load($)
    if (args === '') {
      return {
        text:
          run === null
            ? 'No unattended stretch. /solo 8h starts one; put what to work on after the time to start right away.'
            : statusText(run, now),
      }
    }
    if (/^go$/i.test(args)) {
      if (run === null || run.phase !== 'briefing') return { text: run === null ? 'No stretch to start: /solo 8h starts one.' : 'The stretch is already under way.' }
      const started = await go($, run)
      $.clock.after(0, () => {
        void $.prompt.submit({ text: goText(settings) }).catch(() => undefined)
      })

      return { text: `Unattended from now: ${span(started.span)}. Claude takes it from here.` }
    }
    if (/^(stop|off|end|cancel)$/i.test(args)) {
      if (run === null) return { text: 'No unattended stretch to stop.' }
      await save($, null)
      $.ui.status(undefined)

      return { text: `Ended the unattended stretch after ${span(now - run.startedAt)}. Claude may ask you things again.` }
    }
    const tonight = /^tonight(?:\s+(off|no|cancel))?$/i.exec(args)
    if (tonight !== null) {
      if (run === null || run.phase === 'wrapping') return { text: 'No stretch running for away-work to follow: start one first (/solo 3h), then say "go on tonight".' }
      if (run.isAway) return { text: "This already is tonight's away-work; it ends as any stretch does." }
      const length = tonight[1] === undefined ? settings.awayMs : 0
      await save($, { ...run, tonight: length })

      return { text: length > 0 ? `Away-work follows this stretch for ${span(length)}, tonight only. /solo tonight off cancels it.` : 'No away-work after this stretch.' }
    }
    const more = /^\+\s*(\S+)$/.exec(args)
    if (more !== null) return { text: await extend($, run, more[1] ?? '', now, settings) }
    const [first = '', ...rest] = args.split(/\s+/)
    const asked = parseSpan(first)
    if (asked === null) return { text: 'Give the time first, like /solo 8h, /solo 90m or /solo 2h30m, then what to work on if you like.' }
    if (asked < MIN_SPAN) return { text: 'A stretch is 10 minutes at least.' }
    const behind = await modsBehind($)
    if (behind !== null) return { text: behindText(behind) }
    const started = await arm($, now, asked, settings.briefFirst)
    questionsUntil = 0
    stopFreeUntil = 0
    isAnswering = false
    const task = rest.join(' ').trim()
    if (started.phase === 'briefing') {
      if (task !== '') {
        $.clock.after(0, () => {
          void $.prompt.submit({ text: task, asUser: true }).catch(() => undefined)
        })
      }
      return {
        text: `A ${span(started.span)} stretch, after a briefing: Claude asks you its questions now, all at once. Answer them, and the clock starts when Claude begins working (or on its own after ${span(BRIEF_MAX_MS)} without an answer); from then on it asks nothing, keeps going, and at the end sends the report to your phone. ${task === '' ? 'Send what to work on.' : 'Starting the briefing now.'} /solo go starts it now; /solo stop calls it off.`,
      }
    }
    if (task !== '') {
      $.clock.after(0, () => {
        void $.prompt.submit({ text: task, asUser: true }).catch(() => undefined)
      })
    }
    const length = span(started.endsAt - now)

    return {
      text: `Unattended for ${length}: Claude won't ask you anything (questions get written down), keeps going while time is left, and at the end wraps up and sends the report to your phone. ${task === '' ? 'Send what to work on.' : 'Starting on it now.'} /solo shows the time left; /solo stop ends it.`,
    }
  })

  on('prompt.submit', async ($, e, next) => {
    if (e.command !== undefined) return next(e)
    const now = await $.clock.now()
    let run = await load($)
    const isFromHandoff = e.origin.kind === 'plugin' && e.origin.name === 'handoff'
    // The fresh conversation this mod asked for, starting: the stretch goes on.
    const isRefresh = run !== null && run.refreshAt > 0 && isFromHandoff
    // One someone else asked for that goes straight on (the person's /fresh --go): it goes on too.
    const isGoOn = !isRefresh && run !== null && run.phase === 'on' && isFromHandoff && e.text.trim() === HANDOFF_GO_PROMPT
    if (isRefresh && run !== null) {
      run = { ...run, refreshAt: 0 }
      await save($, run)
    }
    if (isGoOn && run !== null) {
      run = { ...run, refreshed: run.refreshed + 1 }
      await save($, run)
    }
    // Typed here or in the app, or the person's words from their phone (a mod's asUser prompt).
    const isPerson = !isRefresh && !isGoOn && (e.origin.kind === 'composer' || e.origin.kind === 'bridge' || (e.origin.kind === 'plugin' && e.origin.asUser === true))
    const extendAsked = isPerson ? EXTEND_TEXT.exec(e.text.trim()) : null
    if (extendAsked !== null) {
      const said = await extend($, run, extendAsked[1] ?? '', now, settings)
      $.ui.toast(`${said} (from your message)`, { timeoutMs: 15_000 })

      return next({ ...e, context: [...(e.context ?? []), `The solo mod read the owner's message as the command /solo +${extendAsked[1] ?? ''} and ran it: ${said} Tell the owner in a line; it needs nothing else.`] })
    }
    if (isPerson && run !== null && endsStretch(e.text)) {
      await save($, null)
      $.ui.status(undefined)
      $.ui.toast('Ended the unattended stretch (from your message).', { timeoutMs: 15_000 })

      return next({ ...e, context: [...(e.context ?? []), 'The solo mod ended the unattended stretch: the owner is back, so ask them as usual.'] })
    }
    const wantsTonight = isPerson && optsInTonight(e.text)
    if (wantsTonight && run !== null && run.phase !== 'wrapping' && !run.isAway && run.tonight === 0) {
      run = { ...run, tonight: settings.awayMs }
      await save($, run)
      $.ui.toast(`Away-work follows this stretch for ${span(settings.awayMs)}, tonight only (from your message). /solo tonight off cancels it.`, { timeoutMs: 20_000 })
      e = { ...e, context: [...(e.context ?? []), `The solo mod noted the owner's opt-in: when this unattended stretch ends, ${span(settings.awayMs)} of away-work follows, tonight only.`] }
    }
    if (isPerson && run === null && settings.autoArm) {
      const asked = spanIn(e.text)
      const behind = asked === null ? null : await modsBehind($)
      if (behind !== null) {
        $.ui.toast("No stretch started: this machine's mods are behind. Run tools/install-mods.sh and restart.", { timeoutMs: 20_000 })

        return next({ ...e, context: [...(e.context ?? []), `The solo mod did not start the unattended stretch the owner asked for, and the owner is still here. ${behindText(behind)} Tell the owner this first, and do not work unattended.`] })
      }
      if (asked !== null && settings.briefFirst && !NO_BRIEF.test(e.text)) {
        run = await arm($, now, asked, true)
        if (wantsTonight) {
          run = { ...run, tonight: settings.awayMs }
          await save($, run)
        }
        isBriefed = true
        $.ui.toast(`A ${span(asked)} stretch, after Claude's questions (from your message). /solo go starts it now; /solo stop calls it off.`, { timeoutMs: 20_000 })

        return next({ ...e, context: [...(e.context ?? []), briefNote(asked, settings)] })
      }
      if (asked !== null) {
        run = await arm($, now, asked, false)
        if (wantsTonight) {
          run = { ...run, tonight: settings.awayMs }
          await save($, run)
        }
        // The message that starts it may ask for questions first.
        questionsUntil = now + PRESENT_MS
        stopFreeUntil = 0
        isAnswering = false
        $.ui.toast(`Unattended for ${span(asked)} (from your message). /solo shows the time left; /solo stop ends it.`, { timeoutMs: 20_000 })

        return next({
          ...e,
          context: [
            ...(e.context ?? []),
            `${note(run.endsAt - now, settings)} The solo mod started this stretch from the owner's message; they can still answer questions for the next 10 minutes.`,
          ],
        })
      }
    }
    if (run === null || run.phase === 'wrapping') return next(e)
    // In the briefing the owner is here: their messages are answers.
    if (run.phase === 'briefing') {
      // A message after the briefing's first one answers Claude's questions.
      if (isPerson && isBriefed) isBriefAnswered = true
      const line = isBriefed ? 'Unattended stretch (/solo): still the briefing, and the owner is here. When their questions are settled, start the work.' : briefNote(run.span, settings)
      isBriefed = true

      return next({ ...e, context: [...(e.context ?? []), line] })
    }
    const left = run.endsAt - now
    let line = note(left, settings)
    if (isRefresh) line = `${line} ${FRESH_START_NOTE}`
    if (isGoOn) line = `${line} ${FRESH_GO_NOTE}`
    if (isPerson) {
      isAnswering = true
      line = `Unattended stretch (/solo): ${span(left)} left. The owner just wrote, so they are here for now: answer them directly.`
    }
    lastNoteAt = now

    return next({ ...e, context: [...(e.context ?? []), line] })
  }).catch(($, e, next) => next(e))

  on('tool.call', async ($, e, next) => {
    // Another mod's own calls are not Claude's work, and get no reminders.
    if (e.agentId !== undefined || next.origin.plugin !== 'engine') return next(e)
    const run = await load($)
    if (run === null || run.phase === 'wrapping') return next(e)
    if (run.phase === 'briefing') {
      const ran = await next(e)
      if (ran.deny !== undefined) return ran
      if (ASKING.has(e.tool)) {
        if (ran.isError !== true) isBriefAnswered = true
        return ran
      }
      // Reading the project, by any tool, is part of the briefing. Changing a
      // file, or any work once the owner has answered, is the work begun.
      if (ran.isReadOnly === true || (!CHANGING.has(e.tool) && !isBriefAnswered)) return ran
      const started = await go($, run)

      return { ...ran, context: [...(ran.context ?? []), goNote(started.span, settings)] }
    }
    const now = await $.clock.now()
    const left = run.endsAt - now
    const mayAsk = isAnswering || now < questionsUntil
    if (e.tool === 'AskUserQuestion' && left > 0 && !mayAsk) {
      await save($, { ...run, deferred: run.deferred + 1 })
      return {
        deny: `solo: the owner is away (unattended stretch, ${span(left)} left) and can't answer. Take the safest reversible default, write the question and your default in ${settings.deferTo}, and carry on.`,
      }
    }
    const ran = await next(e)
    if (ran.deny !== undefined) return ran
    if (e.tool === 'AskUserQuestion') questionsUntil = (await $.clock.now()) + PRESENT_MS
    // Reading is not work: a turn of reads only counts as an idle stop.
    if (ran.isReadOnly !== true) toolsSinceStop += 1
    // Past the size: Claude ends its turn, and the stop goes on in a fresh
    // conversation. Asked again if it grows another quarter regardless.
    if (run.refreshAt === 0 && left >= STOP_FLOOR && now >= refreshPausedUntil && now - lastSizeAt >= MINUTE) {
      lastSizeAt = now
      const { tokens, limit } = await sizeOf($, settings)
      if (limit > 0 && tokens >= limit && (askedAtTokens === 0 || tokens >= askedAtTokens * 1.25)) {
        askedAtTokens = tokens
        lastNoteAt = now
        return { ...ran, context: [...(ran.context ?? []), freshEndNote(tokens)] }
      }
    }
    const isDue = left <= 0 ? !isEndNoted : settings.reminderMs > 0 && now - lastNoteAt >= settings.reminderMs
    if (!isDue) return ran
    lastNoteAt = now
    if (left <= 0) isEndNoted = true

    return { ...ran, context: [...(ran.context ?? []), left <= 0 ? END_NOTE : note(left, settings)] }
  }).catch(($, e, next) => next(e))

  on('classic.Stop', async ($, e, next) => {
    const result = await next(e)
    const worked = toolsSinceStop
    toolsSinceStop = 0
    const jobs = (e.background_tasks ?? []).filter(job => !jobsInherited.has(job.id))
    for (const job of jobs) jobsSeen.add(job.id)
    const run = await load($)
    if (run !== null && run.phase === 'briefing' && result.block === undefined) {
      const said = (e.last_assistant_message ?? '').trim().split('\n').filter(line => line.trim() !== '').pop() ?? ''
      // Waiting on the owner's answers, or on its own agents still reading.
      if (/\?[\s*_)]*$/.test(said) || !settings.keepGoing || jobs.length > 0) return result
      // Ended with no question left: the briefing is over and the work starts.
      const started = await go($, run)

      return { ...result, block: keepGoing(started.span, settings) }
    }
    if (run === null || run.phase !== 'on' || !settings.keepGoing || result.block !== undefined) return result
    const now = await $.clock.now()
    const left = run.endsAt - now
    if (left < STOP_FLOOR) return result
    const lastLine = (e.last_assistant_message ?? '').trim().split('\n').filter(line => line.trim() !== '').pop() ?? ''
    // The owner may be here, and the turn ends on a question to them.
    const isAskingOwner = (isAnswering || now < questionsUntil) && /\?[\s*_)]*$/.test(lastLine)
    // Past the size: the stretch goes on in a fresh conversation at this stop.
    // Background work does not hold it up (its notices reach the fresh
    // conversation), nor does the owner having just written, unless the turn
    // asks them something.
    if (run.refreshAt === 0 && now >= refreshPausedUntil && !isAskingOwner) {
      const { tokens, limit } = await sizeOf($, settings)
      if (limit > 0 && tokens >= limit) {
        await startRefresh($, run, tokens)
        return result
      }
    }
    if (isAnswering || now < stopFreeUntil) return result
    // Something will wake the session: a background job's end or a timer.
    if (jobs.length > 0 || (e.session_crons?.length ?? 0) > 0) {
      // A turn that did work and stops on a running job is told once, for that
      // set of jobs, to start the next piece of work beside it. A stop with
      // nothing new done waits quietly: the job's end wakes the session.
      const running = jobs.map(job => job.id).sort().join(' ')
      waitNudges = waitNudges.filter(at => now - at < HOUR)
      if (!settings.useWaits || jobs.length === 0 || worked === 0 || running === waitNudgedFor || waitNudges.length >= MAX_WAIT_NUDGES_PER_HOUR) return result
      waitNudgedFor = running
      waitNudges.push(now)

      return { ...result, block: waitNote(left, jobs.length) }
    }
    // Right after the owner started the stretch they may still be here: a
    // turn that ends on a question to them may stop.
    if (isAskingOwner) return result
    idleStops = worked > 0 ? 0 : idleStops + 1
    nudges = nudges.filter(at => now - at < HOUR)
    if (idleStops >= IDLE_STOPS || nudges.length >= MAX_NUDGES_PER_HOUR) {
      idleStops = 0
      const said = firstLine(e.last_assistant_message ?? '')
      $.ui.toast(`Claude stopped with ${span(left)} of the stretch left.`, { timeoutMs: 20_000 })
      // No alert while the owner may still be here; sent off the stop's path.
      if (now >= questionsUntil) {
        $.clock.after(0, () => {
          void phone($, `Claude stopped with ${span(left)} of the stretch left`, said, 'warning', STOPPED_BUTTONS).catch(() => undefined)
        })
      }

      return result
    }
    nudges.push(now)
    await save($, { ...run, kept: run.kept + 1 })

    return { ...result, block: keepGoing(left, settings) }
  }).catch(($, e, next) => next(e))

  on('classic.UserPromptSubmit', async ($, e, next) => {
    const result = await next(e)
    if (isBriefed) return result
    const run = await load($)
    if (run === null || run.phase !== 'briefing') return result
    isBriefed = true

    return { ...result, additionalContext: [...(result.additionalContext ?? []), briefNote(run.span, settings)] }
  }).catch(($, e, next) => next(e))

  on('turn.start', async ($, e, next) => {
    if (e.agentId === undefined && e.text.includes(WRAP_MARK)) wrapTurnId = e.turnId

    return next(e)
  })

  on('turn.complete', async ($, e, next) => {
    const result = await next(e)
    if (e.agentId !== undefined) return result
    if (isAnswering) {
      // The owner has their answer; they may still reply for a while.
      isAnswering = false
      const now = await $.clock.now()
      questionsUntil = now + PRESENT_MS
      stopFreeUntil = now + PRESENT_MS
    }
    if (wrapTurnId === '' || e.turnId !== wrapTurnId) return result
    wrapTurnId = ''
    const run = await load($)
    if (run === null || run.phase !== 'wrapping') return result
    await save($, null)
    $.ui.status(undefined)
    const summary = firstLine(e.answer)
    $.ui.toast(`Unattended stretch over${summary === '' ? '.' : `: ${summary}`}`, { timeoutMs: 30_000 })
    const report = opening(e.answer)
    $.clock.after(0, () => {
      void phone($, 'Unattended stretch over', report, 'checkered_flag', OVER_BUTTONS).catch(() => undefined)
    })

    return result
  })
}
