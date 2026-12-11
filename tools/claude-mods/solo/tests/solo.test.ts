import { expect, mock, test } from 'claude-code/testing'
import type { Engine } from 'claude-code/testing'
import type { On } from 'claude-code'

import { endsStretch, optsInTonight, spanIn } from '../hooks/register'
import { refusals } from './refusals'

const NOW = 1_800_000_000_000
const MINUTE = 60_000
const HOUR = 60 * MINUTE
const ROOT = '/home/void/Projects/reclaimer'

type World = {
  sessionId: string
  toasts: string[]
  pushes: string[]
  contexts: string[]
  submits: string[]
  statuses: (string | undefined)[]
  /** The conversation's size, as the status line has it. */
  tokens: number
  /** Each /fresh another mod ran, by its arguments. */
  freshes: string[]
  /** What tools/install-mods.sh --check prints when a mod is behind ('': all current). */
  behind: string
}

function engine(on: On, stored: Record<string, unknown> = {}) {
  const world: World = { sessionId: 'session-1', toasts: [], pushes: [], contexts: [], submits: [], statuses: [], tokens: 50_000, freshes: [], behind: '' }
  const clock = mock.clock(on, { now: NOW })
  mock.store(on, stored)
  on('session.start', (_, e) => ({ cwd: e.cwd }))
  on('command.register', (_, e) => ({ value: { command: e.name } }))
  on('session.root', () => ({ value: ROOT }))
  on('session.id', () => ({ value: world.sessionId }))
  on('ui.log', () => ({ value: undefined }))
  on('ui.status', (_, e) => {
    world.statuses.push(e.text)

    return { value: undefined }
  })
  on('ui.toast', (_, e) => {
    world.toasts.push(e.text)

    return { value: undefined }
  })
  on('tool.call', (_, e) => {
    if (e.tool === 'PushNotification') world.pushes.push(e.message)
    if (e.tool === 'Read') return { result: {}, isReadOnly: true }

    return { result: {} }
  })
  on('prompt.submit', (_, e) => {
    world.contexts.push(...(e.context ?? []))
    if (e.origin.kind === 'plugin') world.submits.push(e.text)

    return { text: e.text, origin: e.origin }
  })
  on('process.run', (_, e) => ({
    value: { exitCode: e.argv.join(' ').includes('install-mods.sh --check') && world.behind !== '' ? 1 : 0, stdout: world.behind, stderr: '', isStdoutTruncated: false, isStderrTruncated: false },
  }))
  on('classic.Stop', () => ({}))
  on('classic.SessionStart', () => ({}))
  on('classic.UserPromptSubmit', () => ({}))
  on('session.usage', () => ({ value: { startedAt: 0, context: { tokens: world.tokens, window: 1_000_000, percent: 5 } } as never }))
  on('command.list', () => ({ value: [{ name: 'fresh', description: 'Fresh start', source: 'plugin' as const, plugin: 'handoff' }] }))
  on('command.run', { command: 'fresh' }, (_, e) => {
    world.freshes.push(e.args ?? '')

    return { text: '' }
  })
  on('turn.start', (_, e) => ({ turnId: e.turnId }))
  on('turn.complete', (_, e) => ({ text: e.answer }))

  return { world, clock }
}

function typed($: Engine, args: string) {
  return $.command.run({ command: 'solo', args, origin: { kind: 'bridge' }, presentation: { isFullscreen: false, columns: 60 } })
}

function said($: Engine, text: string) {
  return $.prompt.submit({ text, origin: { kind: 'bridge' }, wait: false })
}

async function turn($: Engine, id: string, text: string, answer = 'Done.') {
  await $.turn.start({ text, turnId: id })
  await $.turn.complete({ answer, durationMs: 1000, isAborted: false, turnId: id, reason: 'answer' })
}

function stop($: Engine, message = 'Landed PR 3.', background: { id: string }[] = []) {
  return $.classic.Stop({
    stop_hook_active: false,
    last_assistant_message: message,
    background_tasks: background.map(task => ({ ...task, type: 'shell', status: 'running', description: 'verify' })),
  })
}

function work($: Engine) {
  return $.tool.call({ tool: 'Bash', command: 'make' })
}

function ask($: Engine) {
  return $.tool.call({
    tool: 'AskUserQuestion',
    questions: [{ question: 'Which hatch first?', header: 'Hatch', multiSelect: false, options: [{ label: 'Iris', description: '' }, { label: 'Slide', description: '' }] }],
  })
}

test('/solo 8h: questions are refused and written down, and Claude hears the time left', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })

  expect((await typed($, '8h')).text).toMatch(/^Unattended for 8h: Claude won't ask you anything/)
  const refused = await ask($)
  expect(refused.deny).toMatch(/^solo: the owner is away \(unattended stretch, 8h left\)/)
  expect(refused.deny).toMatch(/Decisions pending/)

  await clock.advance(21 * MINUTE)
  const read = await $.tool.call({ tool: 'Read', file_path: '/x' })
  expect(read.context?.[0]).toMatch(/^Unattended stretch \(\/solo\): 7h39m left\./)
  expect((await $.tool.call({ tool: 'Read', file_path: '/y' })).context).toBeUndefined()
  expect(world.statuses[world.statuses.length - 1]).toBe('solo 7h39m left')
  expect((await typed($, '')).text).toBe('Unattended: 7h39m left of 8h. 1 question written down instead of asked. /solo +1h adds time; /solo stop ends it.')
})

test('"go autonomous for 12 hours" starts a stretch that still lets Claude ask for 10 minutes; "stop the autonomous…" ends it', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)

  await said($, 'Can you go autonomous for 8 hours tomorrow?')
  expect(world.contexts).toEqual([])

  await said($, 'I am about to let you go at this mod unattended for 12 plus hours. Any unanswered questions or ideas you need from me before this extended session? I expect you to make the most of it.')
  expect(world.toasts).toEqual(['Unattended for 12h (from your message). /solo shows the time left; /solo stop ends it.'])
  expect(world.contexts[0]).toMatch(/they can still answer questions for the next 10 minutes\.$/)
  expect((await ask($)).deny).toBeUndefined()
  await clock.advance(9 * MINUTE)
  expect((await ask($)).deny).toBeUndefined() // they answered the last one: 10 more minutes
  await clock.advance(11 * MINUTE)
  expect((await ask($)).deny).toMatch(/owner is away/)

  await said($, 'Stop the autonomous activity after this PR and explain what we accomplished.')
  expect(world.contexts[world.contexts.length - 1]).toBe('The solo mod ended the unattended stretch: the owner is back, so ask them as usual.')
  expect((await typed($, '')).text).toMatch(/^No unattended stretch/)
})

test('the words that start or end a stretch', () => {
  expect(spanIn('I need you to work for 1-3 hours autonomously, go ahead and ask any more questions you may need')).toBe(3 * HOUR)
  expect(spanIn('Go autonomous for the next 8 or so hours. Quit in 8 hours.')).toBe(8 * HOUR)
  expect(spanIn('work 30 minutes without interrupting')).toBe(30 * MINUTE)
  expect(spanIn('Execute as many phases autonomously as you can.')).toBeNull()
  expect(spanIn('The verify should finish in 30 minutes, then land it.')).toBeNull()
  expect(spanIn("Don't go autonomous for 8 hours, I'll be around.")).toBeNull()
  expect(endsStretch('Stop the autonomous activity after this PR and explain where we are.')).toBe(true)
  expect(endsStretch("Don't stop the autonomous run, just tell me how it's going.")).toBe(false)
  expect(endsStretch('Stop the client and take a screenshot.')).toBe(false)
  expect(endsStretch("keep going on your own until then, don't stop")).toBe(false)
  expect(endsStretch('Keep working autonomously, no need to stop for me')).toBe(false)
  expect(endsStretch('The autonomous probe should stop at walls')).toBe(false)
  expect(endsStretch('ok, stop working on your own and show me')).toBe(true)
})

test('the phone\'s buttons say what starts or ends a stretch, and a message from the phone counts as the owner\'s', { options: { briefFirst: false } }, async ($, on) => {
  // The words solo's own buttons send back, as the phone mod passes them on
  expect(spanIn('(from my phone) Keep going autonomously for another 2 hours.')).toBe(2 * HOUR)
  expect(endsStretch('(from my phone) End the autonomous run now: finish or park what you are doing and write the report.')).toBe(true)
  expect(spanIn('(from my phone) Keep going.')).toBeNull()
  expect(endsStretch('(from my phone) Keep going.')).toBe(false)

  const { world } = engine(on)
  await $.prompt.submit({ text: '(from my phone) Go autonomous for 3 hours on the sweep.', origin: { kind: 'plugin', name: 'phone', asUser: true }, wait: false })
  expect(world.toasts).toEqual(['Unattended for 3h (from your message). /solo shows the time left; /solo stop ends it.'])
  // A mod's own message, not the person's words, starts nothing
  await $.prompt.submit({ text: 'Go autonomous for 5 hours.', origin: { kind: 'plugin', name: 'other' }, wait: false })
  expect(world.toasts.length).toBe(1)
})

test('past the size, Claude ends its turn and the stretch goes on in a fresh conversation from a handoff', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })
  await typed($, '8h')

  // Small: nothing asked, and a stop is turned back as ever
  expect((await work($)).context ?? []).toEqual([])
  expect((await stop($)).block).toMatch(/^Unattended stretch/)

  world.tokens = 260_000
  await clock.advance(2 * MINUTE)
  const asked = await work($)
  expect(asked.context?.join('\n')).toMatch(/this conversation is at 260k tokens.*end your turn: the solo mod saves a handoff/)
  // Asked once, not at every step
  await clock.advance(2 * MINUTE)
  expect((await work($)).context ?? []).toEqual([])

  // The stop goes through, and a fresh conversation is asked for that goes straight on
  const stopped = await stop($, 'Committed the sweep fix; next is the hit event test.')
  expect(stopped.block).toBeUndefined()
  await clock.settle()
  expect(world.freshes).toEqual(['--go'])
  expect(world.toasts.at(-1)).toBe('Context at 260k: the stretch goes on in a fresh conversation from a handoff.')

  // The handoff mod's prompt starting it is the stretch going on, not the owner back
  world.tokens = 40_000
  await $.prompt.submit({ text: 'Continue from the handoff.', origin: { kind: 'plugin', name: 'handoff', asUser: true }, wait: false })
  expect(world.contexts.at(-1)).toMatch(/^Unattended stretch \(\/solo\): 7h5\dm left\..*This is a fresh conversation the solo mod started from a handoff/)
  expect((await ask($)).deny).toMatch(/owner is away/)
  expect((await typed($, '')).text).toMatch(/Went on in a fresh conversation from a handoff 1 time, to keep the context small\./)
  // Twelve minutes on, nothing more happens: it came
  await clock.advance(13 * MINUTE)
  expect(world.submits.filter(text => text.includes('did not happen'))).toEqual([])
})

test('a fresh start that never comes: Claude is told to carry on here, and none is tried for half an hour', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })
  await typed($, '8h')
  world.tokens = 300_000

  expect((await stop($)).block).toBeUndefined()
  await clock.settle()
  expect(world.freshes).toEqual(['--go'])
  await clock.advance(12 * MINUTE)
  expect(world.submits.at(-1)).toBe("The solo mod's fresh start did not happen, so this conversation goes on: carry on with the unattended stretch's work.")

  // For half an hour stops are turned back as before, and nothing asks Claude to end its turn
  await clock.advance(MINUTE)
  expect((await work($)).context ?? []).toEqual([])
  expect((await stop($)).block).toMatch(/^Unattended stretch/)
  expect(world.freshes.length).toBe(1)
  await clock.advance(30 * MINUTE)
  await work($)
  expect((await stop($)).block).toBeUndefined()
  await clock.settle()
  expect(world.freshes).toEqual(['--go', '--go'])
})

test('past the size, background work running or the owner just here does not hold up the fresh start; a question to them does', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await typed($, '2h')
  world.tokens = 340_000

  // The owner says go and the turn answering them ends on a question: they may answer, so no fresh start
  await said($, 'Go')
  expect((await stop($, 'Before I start: Iris first?')).block).toBeUndefined()
  await clock.settle()
  expect(world.freshes).toEqual([])
  await turn($, 't1', 'Go', 'Before I start: Iris first?')

  // Every turn ends with a verify running in the background, and the owner wrote a minute ago
  await clock.advance(MINUTE)
  await work($)
  expect((await stop($, 'The verify is running in the background; it lands when it passes.', [{ id: 'b1' }])).block).toBeUndefined()
  await clock.settle()
  expect(world.freshes).toEqual(['--go'])
})

test("the person's /fresh --go mid-stretch goes straight on, not as the owner back; a plain /fresh's recap is theirs", { options: { briefFirst: false } }, async ($, on) => {
  const { world } = engine(on)
  await typed($, '8h')

  // The handoff mod's prompt with no fresh start asked for by solo: the stretch still goes on
  await $.prompt.submit({ text: 'Continue from the handoff.', origin: { kind: 'plugin', name: 'handoff', asUser: true }, wait: false })
  expect(world.contexts.at(-1)).toMatch(/^Unattended stretch \(\/solo\): 8h left\..*This is a fresh conversation started from a handoff, to go straight on/)
  expect((await ask($)).deny).toMatch(/owner is away/)
  await work($)
  expect((await stop($)).block).toMatch(/^Unattended stretch/)
  expect((await typed($, '')).text).toMatch(/Went on in a fresh conversation from a handoff 1 time, to keep the context small\./)

  // A recap asks them, so it is the owner's
  await $.prompt.submit({ text: 'Recap the handoff and ask me before going on.', origin: { kind: 'plugin', name: 'handoff', asUser: true }, wait: false })
  expect(world.contexts.at(-1)).toMatch(/The owner just wrote, so they are here for now: answer them directly\.$/)
})

test('the turn that starts a stretch may end on questions for the owner, with no alert',{ options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)

  await said($, 'Go autonomous for 8 hours on the hatches. Ask me anything first.')
  expect((await stop($, 'Two questions before I start:\n1. Iris first?\n2. Sliding hatches too?')).block).toBeUndefined()
  // Stops with nothing done are still nudged, but no alert goes out while they may be here.
  expect((await stop($, 'Starting.')).block).toBeDefined()
  expect((await stop($, 'Done for now.')).block).toBeUndefined()
  await clock.settle()
  expect(world.pushes).toEqual([])
})

test('a Stop with time left is turned back twice at most without work, then let through with a push', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await typed($, '2h')

  await work($)
  expect((await stop($)).block).toMatch(/^Unattended stretch \(\/solo\): 2h left and the owner is away\. Carry on/)
  // A turn that only read counts as idle: one more nudge, then it may stop.
  await $.tool.call({ tool: 'Read', file_path: '/x' })
  expect((await stop($)).block).toBeDefined()
  expect((await stop($, 'Everything left waits on the owner: the hatch calls.\nDetails…')).block).toBeUndefined()
  await clock.settle()
  expect(world.pushes).toEqual(['[reclaimer] Claude stopped with 2h of the stretch left: Everything left waits on the owner: the hatch calls.'])

  // A background job will wake the session: no nudge.
  expect((await stop($, 'Waiting on verify.', [{ id: 'b1' }])).block).toBeUndefined()
})

test('a turn that did work and stops on a running job is told once to use the wait; a stop with nothing new, or the same jobs, waits quietly', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await typed($, '2h')

  // The ship started in the background, then the turn ended: told to start the next piece beside it.
  await work($)
  expect((await stop($, 'Shipping PR 3 in the background.', [{ id: 'b1' }])).block).toMatch(
    /^Unattended stretch \(\/solo\): 2h left, and a background job is still running; its end will wake you\. Don't sit idle on it: start the next piece of work that doesn't need its result/,
  )
  // It did more, and stops again on the same job: no second nudge for it.
  await work($)
  expect((await stop($, 'PR 4 is written; its tests wait for the ship.', [{ id: 'b1' }])).block).toBeUndefined()
  // Nothing new done: it waits quietly.
  expect((await stop($, 'Waiting on the ship.', [{ id: 'b1' }])).block).toBeUndefined()
  // A new job started: one nudge for the new set.
  await work($)
  expect((await stop($, 'Shipping PR 4 too.', [{ id: 'b1' }, { id: 'b2' }])).block).toMatch(/2 background jobs are still running/)
  await clock.settle()
  expect(world.pushes).toEqual([])
})

test('after a /clear, jobs an earlier conversation left running are not this one\'s to wait on', { options: { briefFirst: false } }, async ($, on) => {
  const { world } = engine(on)
  await typed($, '2h')
  await work($)
  expect((await stop($, 'Shipping PR 3.', [{ id: 'old1' }, { id: 'old2' }, { id: 'old3' }])).block).toMatch(/3 background jobs are still running/)

  // The stretch goes on in a fresh conversation; the three old jobs are still listed.
  world.sessionId = 'session-2'
  await $.classic.SessionStart({ source: 'clear', session_id: 'session-2' })
  await work($)
  expect((await stop($, 'Shipping PR 4.', [{ id: 'old1' }, { id: 'old2' }, { id: 'old3' }, { id: 'new1' }])).block).toMatch(
    /and a background job is still running/,
  )
})

test('with useWaits off, a turn that stops on a running job waits as before', { options: { briefFirst: false, useWaits: false } }, async ($, on) => {
  engine(on)
  await typed($, '2h')

  await work($)
  expect((await stop($, 'Shipping PR 3 in the background.', [{ id: 'b1' }])).block).toBeUndefined()
})

test('nudges stop after six in an hour, however much work comes between', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await typed($, '4h')

  for (let i = 0; i < 6; i += 1) {
    await work($)
    expect((await stop($)).block).toBeDefined()
  }
  await work($)
  expect((await stop($)).block).toBeUndefined()
  await clock.settle()
  expect(world.pushes).toHaveLength(1)
})

test('when the owner writes they count as here until answered and for 10 minutes after', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await typed($, '4h')

  await said($, 'How is it going?')
  expect(world.contexts[0]).toMatch(/The owner just wrote, so they are here for now: answer them directly\.$/)
  expect((await ask($)).deny).toBeUndefined()
  expect((await stop($)).block).toBeUndefined()
  await clock.advance(15 * MINUTE)
  // Still answering them: a long turn keeps them here.
  expect((await stop($)).block).toBeUndefined()
  await turn($, 't1', 'How is it going?')

  await clock.advance(11 * MINUTE)
  expect((await ask($)).deny).toMatch(/owner is away/)
  await work($)
  expect((await stop($)).block).toBeDefined()
})

test("at the end it queues the wrap-up, and only that turn's report goes to the phone", { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })
  await typed($, '1h')

  await clock.advance(61 * MINUTE)
  expect(world.submits).toHaveLength(1)
  expect(world.submits[0]).toMatch(/^The unattended stretch \(\/solo, 1h\) is over\./)
  expect((await typed($, '')).text).toMatch(/wrapping up/)
  expect((await stop($)).block).toBeUndefined()

  // A job's notification turn runs first: not the report.
  await turn($, 't1', '<task-notification>…</task-notification>', 'Verify passed; nothing else to do with it.')
  expect(world.pushes).toEqual([])
  await turn($, 't2', world.submits[0] ?? '', '## Landed 3 PRs; 2 calls wait for you\n\nDetails…')
  await clock.settle()
  expect(world.pushes).toEqual(['[reclaimer] Unattended stretch over: ## Landed 3 PRs; 2 calls wait for you\n\nDetails…'])
  expect((await typed($, '')).text).toMatch(/^No unattended stretch/)
  expect((await ask($)).deny).toBeUndefined()
})

test('a stretch left over from an earlier run is dropped, and one in this conversation survives /clear', { options: { briefFirst: false } }, async ($, on) => {
  const old = { startedAt: NOW - 30 * HOUR, endsAt: NOW - 22 * HOUR, phase: 'on', wrapAt: 0, deferred: 0, kept: 0 }
  const { world } = engine(on, { 'run:session-1': old })
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })

  expect((await typed($, '')).text).toMatch(/^No unattended stretch/)
  expect(world.submits).toEqual([])

  await typed($, '3h')
  world.sessionId = 'session-2'
  await $.classic.SessionStart({ source: 'clear', session_id: 'session-2' })
  expect((await typed($, '')).text).toMatch(/^Unattended: 3h left of 3h\./)
})

test('/solo +1h extends, /solo stop ends, and bad times are explained', { options: { briefFirst: false } }, async ($, on) => {
  engine(on)

  expect((await typed($, 'soon')).text).toMatch(/^Give the time first/)
  expect((await typed($, '5m')).text).toBe('A stretch is 10 minutes at least.')
  await typed($, '2h30m')
  expect((await typed($, '+1h')).text).toBe('Unattended for 3h30m more.')
  expect((await typed($, 'stop')).text).toMatch(/^Ended the unattended stretch after/)
  expect((await ask($)).deny).toBeUndefined()
})

test('/solo +3h sent as a message (typed while Claude works, or with no space) extends too', { options: { briefFirst: false } }, async ($, on) => {
  const { world } = engine(on)

  await said($, '/solo +1h')
  expect(world.toasts.at(-1)).toBe('No stretch running to extend: /solo 8h starts one. (from your message)')
  await typed($, '2h')
  await said($, '/solo+3h')
  expect(world.toasts.at(-1)).toBe('Unattended for 5h more. (from your message)')
  await said($, '/solo + 30m')
  expect(world.toasts.at(-1)).toBe('Unattended for 5h30m more. (from your message)')
  expect((await typed($, '')).text).toMatch(/5h30m/)
  // Only the whole message: words around it leave it alone
  await said($, 'try /solo +1h later')
  expect((await typed($, '')).text).toMatch(/5h30m/)
})

test('a stretch starts with a briefing: Claude asks everything now, and the clock starts when it begins working', async ($, on) => {
  const { world, clock } = engine(on)
  expect((await typed($, '8h finish the hit event')).text).toMatch(/^A 8h stretch, after a briefing: Claude asks you its questions now, all at once\./)
  await clock.settle()
  // The task goes in as the owner's words; the briefing's instructions ride on its turn
  expect(world.submits).toEqual(['finish the hit event'])
  const briefed = await $.classic.UserPromptSubmit({ prompt: 'finish the hit event' })
  expect(briefed.additionalContext?.join('\n')).toMatch(/^Unattended stretch \(\/solo\) of 8h, starting after this briefing: .* ask them now, all at once/)
  expect((await typed($, '')).text).toMatch(/^Briefing for a 8h stretch: Claude asks its questions now/)

  // Reading the project is part of the briefing, by shell commands and subagents too
  await work($)
  await $.tool.call({ tool: 'Agent', description: 'Map the ship layer', prompt: 'Read it.', subagent_type: 'Explore' } as never)
  expect((await typed($, '')).text).toMatch(/^Briefing/)
  // A turn ending while its own agents still read is not the end of the briefing either
  expect((await stop($, 'Reading the repo with two agents.', [{ id: 'a1' }])).block).toBeUndefined()
  expect((await typed($, '')).text).toMatch(/^Briefing/)

  // Asking and reading are part of the briefing; a turn ending on questions waits for the owner
  expect((await ask($)).deny).toBeUndefined()
  await $.tool.call({ tool: 'Read', file_path: '/x' })
  expect((await stop($, '1. Land the sweep first? 2. Keep the old event name?')).block).toBeUndefined()

  // The owner answers 25 minutes in (no timeout while they are here talking), then Claude starts working
  await clock.advance(15 * MINUTE)
  await said($, 'Land the sweep first; keep the name.')
  expect(world.contexts.at(-1)).toBe('Unattended stretch (/solo): still the briefing, and the owner is here. When their questions are settled, start the work.')
  const working = await work($)
  expect(working.context?.join('\n')).toMatch(/^Unattended stretch \(\/solo\): 8h left\..*The briefing is over: the owner is away from now\.$/)
  expect(world.toasts.at(-1)).toBe('Unattended from now: 8h.')

  // From then on, as ever: questions are written down, stops are turned back
  expect((await ask($)).deny).toMatch(/owner is away/)
  expect((await stop($)).block).toMatch(/^Unattended stretch/)
  expect((await typed($, '')).text).toMatch(/^Unattended: 8h left of 8h\./)
})

test('"go autonomous for 4 hours" briefs first; a briefing with nothing to ask starts at the stop; /solo go starts it at once', async ($, on) => {
  const { world, clock } = engine(on)
  await said($, 'Go autonomous for 4 hours on the ship layer.')
  expect(world.toasts.at(-1)).toMatch(/^A 4h stretch, after Claude's questions \(from your message\)/)
  expect(world.contexts.at(-1)).toMatch(/^Unattended stretch \(\/solo\) of 4h, starting after this briefing/)

  // A file changed before any answer is the work begun
  await typed($, 'stop')
  await said($, 'Go autonomous for 4 hours on the ship layer.')
  const edited = await $.tool.call({ tool: 'Edit', file_path: '/x', old_string: 'a', new_string: 'b' })
  expect(edited.context?.join('\n')).toMatch(/The briefing is over: the owner is away from now\.$/)
  await typed($, 'stop')
  await said($, 'Go autonomous for 4 hours on the ship layer.')

  // Claude has nothing to ask and says what it will do: the stop starts the stretch and Claude goes on
  const stopped = await stop($, 'Nothing to ask: I will finish the sweep, then the hit event.')
  expect(stopped.block).toMatch(/^Unattended stretch \(\/solo\): 4h left/)
  expect((await ask($)).deny).toMatch(/owner is away/)

  // "no questions" (the phone's 2 more hours button) starts at once
  await typed($, 'stop')
  await $.prompt.submit({ text: '(from my phone) Keep going autonomously for another 2 hours, no questions.', origin: { kind: 'plugin', name: 'phone', asUser: true }, wait: false })
  expect((await typed($, '')).text).toMatch(/^Unattended: 2h left of 2h\./)

  // /solo go on a new briefing
  await typed($, 'stop')
  await typed($, '2h')
  expect((await typed($, '+1h')).text).toBe('The stretch will be 3h once it starts.')
  expect((await typed($, 'go')).text).toBe('Unattended from now: 3h. Claude takes it from here.')
  await clock.settle()
  expect(world.submits.at(-1)).toMatch(/^Unattended stretch \(\/solo\): the owner said go and is away now\./)
})

test('a briefing with no answer for 20 minutes starts the stretch on Claude\'s own defaults', async ($, on) => {
  const { world, clock } = engine(on)
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })
  await typed($, '6h')
  await clock.advance(19 * MINUTE)
  expect((await typed($, '')).text).toMatch(/^Briefing/)
  await clock.advance(2 * MINUTE)
  expect(world.submits.at(-1)).toMatch(/^Unattended stretch \(\/solo\): the owner did not answer within 20m and is away now\. Take the defaults you proposed/)
  // The clock started then (a minute ago), with the whole 6 hours
  expect((await typed($, '')).text).toMatch(/^Unattended: 5h59m left of 6h\./)
})


test('"go on tonight" during a stretch: away-work follows it once, for four hours, and then ends as any stretch does', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })
  await typed($, '1h')
  await said($, 'Fix the hatch first. And go on tonight.')
  await turn($, 't0', 'Fix the hatch first. And go on tonight.')
  expect(world.toasts.at(-1)).toMatch(/Away-work follows this stretch for 4h, tonight only/)
  expect(world.contexts.join('\n')).toMatch(/4h of away-work follows, tonight only/)
  expect((await typed($, '')).text).toMatch(/Away-work follows for 4h when this ends/)

  await clock.advance(61 * MINUTE)
  expect(world.submits).toHaveLength(1)
  expect(world.submits[0]).toMatch(/is over, and the owner opted in to away-work for tonight: 4h more/)
  expect(world.submits[0]).toMatch(/away-work rules/)
  // Still unattended: a question is written down, not asked.
  expect((await ask($)).deny).toMatch(/./)
  expect((await typed($, '')).text).toMatch(/^Tonight's away-work: 3h\d+m left of 4h\./)
  expect((await typed($, 'tonight')).text).toMatch(/already is tonight's away-work/)

  // The opt-in was for one night: at the end of the four hours comes the ordinary wrap-up, and nothing after it.
  await clock.advance(4 * HOUR + MINUTE)
  expect(world.submits).toHaveLength(2)
  expect(world.submits[1]).toMatch(/^The unattended stretch \(\/solo, 4h\) is over\. Get to a good stopping point/)
  expect((await typed($, '')).text).toMatch(/wrapping up/)
})

test('with no opt-in a stretch ends as before; /solo tonight opts in and off; the words that opt in', { options: { briefFirst: false, awayHours: 2 } }, async ($, on) => {
  const { world, clock } = engine(on)
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })
  expect((await typed($, 'tonight')).text).toMatch(/No stretch running for away-work to follow/)
  await typed($, '1h')
  expect((await typed($, 'tonight')).text).toMatch(/Away-work follows this stretch for 2h, tonight only/)
  expect((await typed($, 'tonight off')).text).toMatch(/No away-work after this stretch/)
  await said($, "Don't go on tonight, I am back at nine.")
  await clock.advance(61 * MINUTE)
  expect(world.submits).toHaveLength(1)
  expect(world.submits[0]).toMatch(/^The unattended stretch \(\/solo, 1h\) is over\. Get to a good stopping point/)

  expect(optsInTonight('ok, go on tonight')).toBe(true)
  expect(optsInTonight('Go on tonight with the known issues')).toBe(true)
  expect(optsInTonight('do not go on tonight')).toBe(false)
  expect(optsInTonight('what went on tonight?')).toBe(false)
  expect(optsInTonight('go on')).toBe(false)
})

test('the message that starts a stretch may carry the opt-in', { options: { briefFirst: false } }, async ($, on) => {
  const { world, clock } = engine(on)
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })
  await said($, 'Go autonomous for 2 hours on the known issues, and go on tonight.')
  expect((await typed($, '')).text).toMatch(/Away-work follows for 4h when this ends/)
  await clock.advance(2 * HOUR + MINUTE)
  expect(world.submits.at(-1)).toMatch(/opted in to away-work for tonight: 4h more/)
})

test("a stretch does not start while the project's mods check fails, by /solo or by the owner's words; once it passes, it starts", { options: { briefFirst: false } }, async ($, on) => {
  const { world } = engine(on)
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })
  world.behind = 'BEHIND  reclaimer-guard: installed 0.1.0, the repository has 0.3.0 (run tools/install-mods.sh)'

  const refused = (await typed($, '2h')).text
  expect(refused).toMatch(/^No stretch started: this machine's mods are behind the project's\./)
  expect(refused).toMatch(/BEHIND {2}reclaimer-guard: installed 0\.1\.0/)
  expect(refused).toMatch(/Run tools\/install-mods\.sh, restart Claude Code/)
  expect((await typed($, '')).text).toMatch(/^No unattended stretch/)

  await said($, 'Go autonomous for 2 hours on the known issues.')
  expect(world.toasts.at(-1)).toMatch(/No stretch started: this machine's mods are behind/)
  expect(world.contexts.join('\n')).toMatch(/did not start the unattended stretch the owner asked for.*BEHIND {2}reclaimer-guard/s)
  expect((await typed($, '')).text).toMatch(/^No unattended stretch/)
  // Nothing is refused or written down: the owner is here.
  expect((await ask($)).deny).toBeUndefined()

  world.behind = ''
  expect((await typed($, '2h')).text).not.toMatch(/No stretch started/)
  expect((await typed($, '')).text).toMatch(/^Unattended: /)
})

// refusals:begin
// Every listed refusal (refusals.ts) still refuses: asked for a stretch while the project's mods check fails, none starts.
// tools/mods_refusals.py holds a branch to that list and to this block: a change to either needs the owner's approved row.
test('every listed refusal still refuses', async ($, on) => {
  const { world } = engine(on)
  await $.session.start({ cwd: ROOT, surface: 'terminal', isInteractive: true })
  expect(refusals.length).toBeGreaterThan(2)
  for (const entry of refusals) {
    world.behind = entry.behind
    world.contexts.length = 0
    const answer = entry.how === 'typed' ? (await typed($, entry.text)).text : (await said($, entry.text), world.contexts.join('\n'))
    expect(`${entry.id}: ${answer}`).toMatch(new RegExp(`^${entry.id}: .*${entry.deny}`, 's'))
    expect(`${entry.id}: ${(await typed($, '')).text}`).toMatch(new RegExp(`^${entry.id}: No unattended stretch`))
  }
})
// refusals:end
