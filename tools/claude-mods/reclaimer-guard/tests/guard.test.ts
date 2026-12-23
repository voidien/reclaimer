import { expect, mock, test } from 'claude-code/testing'
import type { Engine } from 'claude-code/testing'
import type { On, ProcessRunResult } from 'claude-code'

import { segments } from '../hooks/shell'
import { refusals } from './refusals'
import { hidden } from './hidden'

const HOME = '/home/void'
const P = '/home/void/Projects/reclaimer'
const GRADLE = '/usr/lib/jvm/java-21-temurin/bin/java -Xmx64m -cp gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain build'

type World = {
  cwd: string
  root: string
  /** `pgrep -af` output: "pid command" lines. */
  procs: string
  cwds: Record<string, string>
  isLockHeld: boolean
  heldLocks?: string[]
  /** /proc/PID/cmdline (arguments joined with NUL) and the parent's pid, by pid. */
  proc?: Record<string, { argv: string[]; parent: number }>
  ran: string[]
  /** Files an earlier call wrote. */
  files: Record<string, string>
  /** The branch `git symbolic-ref` names. */
  branch: string
  /** What tools/ci_due.py --status prints. */
  due: string
  /** What a mod told the session. */
  submits: string[]
  advance: (ms: number) => Promise<void>
}

function engine(on: On, given: Partial<World> = {}): World {
  const world: World = { cwd: P, root: P, procs: '', cwds: {}, isLockHeld: false, ran: [], files: {}, branch: 'hatch-iris', due: 'Full CI: not due: 3 of 10 game-code merges, no saved-data, chunk or restart-test change.', submits: [], advance: async () => undefined, ...given }
  const clock = mock.clock(on, { now: 1_800_000_000_000 })
  world.advance = ms => clock.advance(ms)
  on('prompt.submit', (_, e) => {
    if (e.origin.kind === 'plugin') world.submits.push(e.text)

    return { text: e.text, origin: e.origin }
  })
  mock.env(on, { HOME })
  mock.store(on)
  on('session.start', (_, e) => ({ cwd: e.cwd }))
  on('command.register', (_, e) => ({ value: { command: e.name } }))
  on('session.cwd', () => ({ value: world.cwd }))
  on('session.root', () => ({ value: world.root }))
  on('ui.log', () => ({ value: undefined }))
  on('fs.read', (_, e) => ({ value: world.files[e.path] ?? '' }))
  on('process.run', (_, e) => {
    const out = (stdout: string, exitCode = 0): { value: ProcessRunResult } => ({
      value: { exitCode, stdout, stderr: '', isStdoutTruncated: false, isStderrTruncated: false },
    })
    const [command, ...args] = e.argv
    if (command === 'flock') return out('', world.isLockHeld || (world.heldLocks ?? []).some(l => args.includes(l)) ? 1 : 0)
    if (command === 'pgrep') return out(world.procs)
    if (command === 'bash' && args.join(' ').includes('ci_due.py --status')) return out(`${world.due}\n`)
    if (command === 'git') return out(world.branch)
    if (command === 'readlink') return out(world.cwds[(args[0] ?? '').split('/')[2] ?? ''] ?? '')
    if (command === 'cat' && /^\/proc\/\d+\/(?:cmdline|stat)$/.test(args[0] ?? '')) {
      const [, , pid, what] = (args[0] ?? '').split('/')
      const known = world.proc?.[pid ?? '']
      if (known === undefined) return out('', 1)

      return out(what === 'cmdline' ? known.argv.map(word => `${word}\0`).join('') : `${pid} (a) b) S ${known.parent} 1 1 0`)
    }

    return out('')
  })
  on('tool.call', (_, e) => {
    world.ran.push(e.tool === 'Bash' ? e.command : `${e.tool} ${'file_path' in e ? e.file_path : ''}`)
    if (e.tool === 'Edit') {
      return {
        result: { filePath: e.file_path, oldString: e.old_string, newString: e.new_string, originalFile: '', structuredPatch: [], userModified: false, replaceAll: false },
      }
    }
    if (e.tool === 'Write') return { result: { type: 'update' as const, filePath: e.file_path, content: e.content, structuredPatch: [], originalFile: '' } }

    return { result: { stdout: '', stderr: '', interrupted: false } }
  })

  return world
}

async function bash($: Engine, command: string): Promise<string | undefined> {
  const ran = await $.tool.call({ tool: 'Bash', command })

  return ran.deny
}

/** What the model reads after the call's result: the guard's warnings, joined. */
async function warnings(
  $: Engine,
  call: { tool: 'Bash'; command: string } | { tool: 'Edit'; file_path: string } | { tool: 'Write'; file_path: string } | { tool: 'Read'; file_path: string },
): Promise<string> {
  const ran =
    call.tool === 'Bash' || call.tool === 'Read'
      ? await $.tool.call(call)
      : call.tool === 'Edit'
        ? await $.tool.call({ ...call, old_string: 'a', new_string: 'b' })
        : await $.tool.call({ ...call, content: 'x' })
  expect(ran.deny).toBeUndefined()

  return (ran.context ?? []).join('\n')
}

function typed($: Engine, args: string) {
  return $.command.run({ command: 'guard', args, origin: { kind: 'composer' }, presentation: { isFullscreen: true, columns: 120 } })
}

test('a git checkout is refused in a worktree while a build runs there, and runs elsewhere', async ($, on) => {
  engine(on, { procs: `4242 ${GRADLE}\n`, cwds: { '4242': `${P}-main` } })

  expect(await bash($, `cd ${P}-main && git checkout hatch-iris`)).toMatch(/a build is running in \/home\/void\/Projects\/reclaimer-main \(pid 4242 `GradleWrapperMain build`/)
  expect(await bash($, `cd ${P}-main && git stash`)).toMatch(/git stash there now changes the files/)
  expect(await bash($, `git -C ${P}-ci checkout main`)).toBeUndefined()
  expect(await bash($, `cd ${P}-main && git stash list && git status`)).toBeUndefined()
})

test('a heavy job outside heavy.sh is refused while another runs, and allowed through heavy.sh or alone', async ($, on) => {
  const world = engine(on, { isLockHeld: true })

  expect(await bash($, `cd ${P}-ci && tools/verify.sh`)).toMatch(/another heavy job is running \(the lock \/tmp\/void-reclaimer-heavy\.lock is held\).*tools\/heavy\.sh tools\/verify\.sh/)
  expect(await bash($, `cd ${P}-ci && tools/heavy.sh tools/verify.sh`)).toBeUndefined()

  world.isLockHeld = false
  expect(await bash($, `cd ${P}-main && ./gradlew build`)).toBeUndefined()
  expect(await bash($, `cd ${P}-main && Q=tools/client-test/quick.sh; $Q start`)).toBeUndefined()

  // A shell that only polls for a script is no heavy job; the script running is.
  world.procs = '555 zsh -c until ! pgrep -f tools/ci-local.sh; do sleep 30; done\n'
  expect(await bash($, `cd ${P}-main && ./gradlew fastTest`)).toBeUndefined()
  world.procs = `777 bash tools/ci-local.sh\n`
  world.cwds = { '777': `${P}-ci` }
  expect(await bash($, `cd ${P}-main && Q=tools/client-test/quick.sh; $Q start`)).toMatch(/pid 777 `bash tools\/ci-local\.sh` in \/home\/void\/Projects\/reclaimer-ci/)
  expect(await bash($, `cd ${P}-main && ./gradlew --stop`)).toBeUndefined()
})

test('tools/ship.sh --precheck runs beside a heavy job, and a plain ship, or one only mentioning the flag, does not', async ($, on) => {
  // n1209m-guard-precheck: the precheck runs only light steps (fastTest through tools/light.sh) before a branch queues.
  const world = engine(on, { isLockHeld: true })
  const at = `cd ${P}-w5 && `

  for (const light of [
    'tools/ship.sh --precheck "Tooling: x" "Tooling: x" body.md',
    "bash tools/ship.sh --precheck 'A' 'A' /home/void/Projects/reclaimer-audit/b.md",
    'tools/ship.sh --faults faults.txt --precheck "A" "A" body.md',
    'tools/ship.sh --precheck --faults faults.txt "A" "A" body.md 2>&1 | tail -5',
    'SHIP_FOLD=1 tools/ship.sh --precheck A A body.md > /tmp/precheck.log',
    'git fetch -q && tools/ship.sh --precheck A A body.md',
  ]) {
    expect(`${light}: ${await bash($, at + light)}`).toBe(`${light}: undefined`)
  }
  for (const heavy of [
    'tools/ship.sh "A" "A" body.md',
    // After the three arguments, or as one of only three, ship.sh reads --precheck as a subject, and the ship runs whole.
    'tools/ship.sh "A" "A" body.md --precheck',
    'tools/ship.sh --precheck "A" body.md',
    // Four words past the flags: ship.sh stops at its usage line, and the guard, reading no ship it knows, counts it heavy.
    'tools/ship.sh --precheck A B C body.md',
    'true && tools/ship.sh x --precheck',
    'tools/ship.sh "A --precheck" "A" body.md',
    'tools/ship.sh "A" "--precheck" body.md',
    'echo --precheck; tools/ship.sh A A body.md',
    // What the guard cannot count is heavy: an unquoted variable, a glob, a substitution.
    'tools/ship.sh --precheck $ARGS',
    'tools/ship.sh --precheck A A *.md',
    'tools/ship.sh --precheck A $(cat t) body.md',
    'tools/ship.sh --precheck A "$(cat t)" body.md',
    'tools/ship.sh --precheck A A body.md 2>&1 >"$LOG"',
    'tools/ship.sh $FLAG A A body.md',
  ]) {
    expect(`${heavy}: ${await bash($, at + heavy)}`).toMatch(/another heavy job is running/)
  }
  // It commits and merges main, so the primary checkout still refuses it.
  world.isLockHeld = false
  expect(await bash($, 'tools/ship.sh --precheck A A body.md')).toMatch(/primary checkout/)
})

test('a running precheck and the fastTest it starts are no clash for heavy.sh, and a running ship is', async ($, on) => {
  const fast = '/usr/lib/jvm/java-21-temurin/bin/java -Xmx64m -cp gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain fastTest -q'
  const world = engine(on, {
    procs: `700 bash tools/ship.sh --precheck A B C body.md\n4242 ${fast}\n`,
    cwds: { '700': `${P}-w5`, '4242': `${P}-w5` },
    proc: {
      '700': { argv: ['bash', 'tools/ship.sh', '--precheck', 'A B', 'C', 'body.md'], parent: 50 },
      '4242': { argv: fast.split(' '), parent: 701 },
      '701': { argv: ['flock', '-o', '/tmp/void-reclaimer-light.lock', './gradlew', 'fastTest', '-q'], parent: 702 },
      '702': { argv: ['bash', 'tools/light.sh', './gradlew', 'fastTest', '-q'], parent: 700 },
      '50': { argv: ['zsh'], parent: 1 },
    },
  })
  const start = `cd ${P}-w6 && tools/heavy.sh tools/verify.sh`

  expect(await bash($, start)).toBeUndefined()
  // Read as /proc gives it, "--precheck" as one of only three arguments is a full ship's subject.
  world.proc = { ...world.proc, '700': { argv: ['bash', 'tools/ship.sh', '--precheck', 'C', 'body.md'], parent: 50 } }
  expect(await bash($, start)).toMatch(/a heavy job is running outside tools\/heavy\.sh \(pid 700/)
  // A process whose line cannot be read counts as heavy.
  world.proc = {}
  expect(await bash($, start)).toMatch(/a heavy job is running outside tools\/heavy\.sh/)
  // A git checkout under the precheck, in its own worktree, is still refused.
  world.proc = { '700': { argv: ['bash', 'tools/ship.sh', '--precheck', 'A', 'B', 'body.md'], parent: 50 } }
  expect(await bash($, `cd ${P}-w5 && git checkout main`)).toMatch(/a build is running in/)
})

test('tools/verify.sh tools runs beside a heavy job, and any other verify, or one the guard cannot be sure of, does not', async ($, on) => {
  // guard-tool-tests: the tool tests alone, with no build, datagen or game.
  const world = engine(on, { isLockHeld: true })
  const at = `cd ${P}-w5 && `

  for (const light of [
    'tools/verify.sh tools',
    'bash tools/verify.sh tools',
    `${P}-w5/tools/verify.sh tools`,
    'tools/verify.sh "tools" > /tmp/tools.log 2>&1',
    'git fetch -q && tools/verify.sh tools | tail -5',
  ]) {
    expect(`${light}: ${await bash($, at + light)}`).toBe(`${light}: undefined`)
  }
  for (const heavy of [
    'tools/verify.sh',
    'tools/verify.sh all',
    'tools/verify.sh all tools',
    'tools/verify.sh tools all',
    'tools/verify.sh $MODE',
    'tools/verify.sh tool*',
    'tools/verify.sh "$(echo tools)"',
    'echo tools; tools/verify.sh',
    'tools/verify.sh tools; tools/verify.sh all',
    'tools/gametest.sh tools',
    'tools/ship.sh tools',
  ]) {
    expect(`${heavy}: ${await bash($, at + heavy)}`).toMatch(/another heavy job is running/)
  }
  // Nothing is built or tested in the primary checkout, the tool tests included.
  world.isLockHeld = false
  expect(await bash($, 'tools/verify.sh tools')).toMatch(/primary checkout/)
})

test('a running tools/verify.sh tools is no clash for heavy.sh, and a running full verify is', async ($, on) => {
  const world = engine(on, {
    procs: '700 bash tools/verify.sh tools\n',
    cwds: { '700': `${P}-w5` },
    proc: { '700': { argv: ['bash', 'tools/verify.sh', 'tools'], parent: 50 }, '50': { argv: ['zsh'], parent: 1 } },
  })
  const start = `cd ${P}-w6 && tools/heavy.sh tools/verify.sh`

  expect(await bash($, start)).toBeUndefined()
  for (const argv of [['bash', 'tools/verify.sh', 'all'], ['bash', 'tools/verify.sh'], ['bash', 'tools/verify.sh', 'tools', 'all'], ['bash', 'tools/ship.sh', 'tools']]) {
    world.proc = { '700': { argv, parent: 50 } }
    expect(await bash($, start)).toMatch(/a heavy job is running outside tools\/heavy\.sh/)
  }
})

test('builds in the primary checkout are refused, and showcase.sh may not sit inside heavy.sh', async ($, on) => {
  engine(on)

  expect(await bash($, './gradlew build')).toMatch(/primary checkout.*Build and test in \/home\/void\/Projects\/reclaimer-main/)
  expect(await bash($, `cd ${P}-main && ./gradlew build`)).toBeUndefined()
  expect(await bash($, `cd ${P}-main && tools/heavy.sh tools/showcase.sh`)).toMatch(/waits on its own lock forever/)
  expect(await bash($, `cd ${P}-main && tools/showcase.sh`)).toBeUndefined()
})

test('tools/ci-local.sh may start from the primary checkout, as it builds in its own', async ($, on) => {
  engine(on)

  expect(await bash($, 'tools/heavy.sh tools/ci-local.sh')).toBeUndefined()
  expect(await bash($, 'tools/heavy.sh ./gradlew build')).toMatch(/primary checkout/)
})

test('a quick.sh stop earlier in the command takes that worktree\'s test client out of the later checks', async ($, on) => {
  const world = engine(on)
  world.procs = '4242 java -cp x net.neoforged.devlaunch.Main\n'
  world.cwds = { '4242': `${P}-w12` }

  // Without the stop, the running client blocks both.
  expect(await bash($, `cd ${P}-w12 && git checkout -b next origin/main`)).toMatch(/a build is running in \S*reclaimer-w12/)
  expect(await bash($, `cd ${P}-w12 && tools/heavy.sh tools/ship.sh "A" "A" body.md`)).toMatch(/heavy job is running/)
  // With it first, neither: quick.sh stop waits for the client to exit.
  expect(await bash($, `cd ${P}-w12 && tools/client-test/quick.sh stop; git checkout -b next origin/main`)).toBeUndefined()
  expect(await bash($, `cd ${P}-w12 && tools/client-test/quick.sh stop && tools/heavy.sh tools/ship.sh "A" "A" body.md`)).toBeUndefined()
  // A stop in another worktree does not clear this one's client.
  expect(await bash($, `cd ${P}-main && tools/client-test/quick.sh stop; cd ${P}-w12 && git checkout -b next origin/main`)).toMatch(/a build is running in \S*reclaimer-w12/)
})

test('kills by a -f pattern are refused unless the pattern cannot match itself', async ($, on) => {
  engine(on)

  expect(await bash($, 'pkill -f runGameTestServer')).toMatch(/kills that shell/)
  expect(await bash($, 'kill $(pgrep -f runGameTestServer)')).toMatch(/kills that shell/)
  expect(await bash($, 'pgrep -f gameTest | xargs kill')).toMatch(/kills that shell/)
  expect(await bash($, 'pkill -f "[r]unGameTestServer"')).toBeUndefined()
  expect(await bash($, 'kill 4242')).toBeUndefined()
})

test('GitHub is refused; the forge and a noreply address are not', async ($, on) => {
  engine(on)

  expect(await bash($, 'gh pr list')).toMatch(/nothing may call GitHub/)
  expect(await bash($, `cd ${P}-main && git push github main`)).toMatch(/nothing may call GitHub/)
  expect(await bash($, `cd ${P}-main && git push origin hatch-iris`)).toBeUndefined()
  expect(
    await bash($, `cd ${P}-main && git -c user.name=voidien -c user.email=99926166+voidien@users.noreply.github.com commit -m "Docs"`),
  ).toBeUndefined()
})

test('gh may read GitHub: runs, workflows, the API with GET and the login, and start the Build workflow on main; every other gh call is refused', async ($, on) => {
  engine(on)

  for (const read of [
    'gh run list --limit 5',
    'gh run view 123 --log-failed',
    'gh run watch 123',
    'gh workflow list',
    'gh auth status',
    'gh api repos/voidien/reclaimer/actions/runs',
    'gh api -X GET repos/voidien/reclaimer/actions/runs -f per_page=5',
    `cd ${P}-main && gh run list`,
    'gh workflow run build.yml',
    'gh workflow run Build --ref main',
    'gh workflow run build.yml -R voidien/reclaimer --ref main -f seed=750354543',
    "gh workflow run 'build.yml' --repo=voidien/reclaimer -r main --field seed=7",
  ]) {
    expect(await bash($, read)).toBeUndefined()
  }
  for (const write of [
    'gh run rerun 123',
    'gh run cancel 123',
    'gh workflow run build.yml --ref some-branch',
    'gh workflow run build.yml -r some-branch',
    'gh workflow run other.yml',
    'gh workflow run build.yml -f seed=7 -f other=1',
    'gh workflow run build.yml -f seed=$(id)',
    'gh workflow run build.yml --json',
    'gh workflow run build.yml build.yml',
    'gh workflow run build.yml -R someone/else',
    'gh workflow run',
    'gh workflow enable build.yml',
    'gh api --method=DELETE repos/voidien/reclaimer/actions/runs/123',
    'gh api graphql -f query=x',
    'gh api repos/voidien/reclaimer/issues --input body.json',
    'gh pr list',
    'gh repo delete voidien/reclaimer',
    'gh',
  ]) {
    expect(await bash($, write)).toMatch(/nothing may call GitHub/)
  }
})

test('outside Void Reclaimer nothing is checked', async ($, on) => {
  engine(on, { cwd: '/home/void/Projects/encore', root: '/home/void/Projects/encore' })

  expect(await bash($, 'gh pr list')).toBeUndefined()
  expect(await bash($, './gradlew build')).toBeUndefined()
})

test('/guard off pauses the checks and /guard on resumes them', async ($, on) => {
  engine(on)
  await $.session.start({ cwd: P, surface: 'terminal', isInteractive: true })

  expect((await typed($, 'off 30')).text).toMatch(/paused for 30 min/)
  expect(await bash($, 'gh pr list')).toBeUndefined()
  expect((await typed($, '')).text).toMatch(/is paused for 30 more min/)
  await typed($, 'on')
  expect(await bash($, 'gh pr list')).toMatch(/GitHub/)
  expect((await typed($, '')).text).toMatch(/Refused since it last loaded: 1; the last just now, github: `gh pr list`/)
})

test('the parser follows cd, heredocs and shell variables', () => {
  const dirs = segments(`cd ${P}-main && git status; cd ../reclaimer-ci && git log`, P, { HOME })
  expect(dirs).toEqual([
    { text: 'git status', dir: `${P}-main` },
    { text: 'git log', dir: `${P}-ci` },
  ])

  // A heredoc written to a note is data; one written to a script is commands.
  expect(segments("cat > note.md <<'EOF'\ngit checkout main\nEOF", P, { HOME }).map(s => s.text)).toEqual(["cat > note.md <<'EOF'"])
  const script = segments("cat > x.sh <<'EOF'\ngit checkout main\nEOF\nbash x.sh", P, { HOME }).map(s => s.text)
  expect(script).toContain('git checkout main')

  expect(segments('J="$HOME/tmp"; timeout 600 env A=1 ls $J', P, { HOME }).map(s => s.text)).toEqual(['ls /home/void/tmp'])
  expect(segments('cd "$W" && git checkout x', P, { HOME })).toEqual([{ text: 'git checkout x', dir: '?' }])
  expect(segments('echo "a; git checkout b" > /dev/null 2>&1', P, { HOME }).map(s => s.text)).toEqual(['echo "a; git checkout b" > /dev/null 2>&1'])
})

test('mentioning a heavy script is not running one', async ($, on) => {
  const world = engine(on)

  for (const read of ['cat tools/verify.sh', "sed -n 1,50p tools/land.sh", 'grep -n x tools/ship.sh', 'git log -- tools/gametest.sh', 'bash -n tools/land.sh', 'pgrep -af gradlew']) {
    expect(await bash($, read)).toBeUndefined()
  }
  world.isLockHeld = true
  expect(await bash($, `cd ${P}-main && git add tools/verify.sh && git commit -m "Run tools/gametest.sh in CI"`)).toBeUndefined()
  expect(await bash($, `cd ${P}-main && bash tools/verify.sh`)).toMatch(/another heavy job is running/)
})

test('heavy.sh is refused while a heavy job runs outside the lock', async ($, on) => {
  const world = engine(on, { procs: `4242 ${GRADLE}\n`, cwds: { '4242': `${P}-main` } })

  expect(await bash($, `cd ${P}-ci && tools/heavy.sh tools/gametest.sh main`)).toMatch(/a heavy job is running outside tools\/heavy\.sh \(pid 4242/)
  world.isLockHeld = true
  expect(await bash($, `cd ${P}-ci && tools/heavy.sh tools/gametest.sh main`)).toBeUndefined()
})

test('heavy.sh is let through while its second slot is held, and a job outside it is refused', async ($, on) => {
  // A job in heavy.sh's slot 2 runs while slot 1 is free (heavy-two-slots): its Gradle is no job outside the lock.
  engine(on, { procs: `4242 ${GRADLE}\n`, cwds: { '4242': `${P}-main` }, heldLocks: ['/tmp/void-reclaimer-heavy.lock.2'] })

  expect(await bash($, `cd ${P}-ci && tools/heavy.sh tools/gametest.sh main`)).toBeUndefined()
  expect(await bash($, `cd ${P}-ci && tools/verify.sh`)).toMatch(/another heavy job is running/)
})

test('git commands that leave the working tree alone run under a build', async ($, on) => {
  engine(on, { procs: `4242 ${GRADLE}\n`, cwds: { '4242': `${P}-main` } })
  const there = `cd ${P}-main && `

  for (const safe of ['git merge-base --is-ancestor a b', 'git reset --soft HEAD~1', 'git reset -q art/rd', 'git restore --staged x', 'git checkout -b hatch', 'git stash list']) {
    expect(await bash($, there + safe)).toBeUndefined()
  }
  for (const risky of ['git checkout -q -B hatch origin/main', 'git reset --hard origin/main', 'git merge main', 'git restore x', 'git clean -fd']) {
    expect(await bash($, there + risky)).toMatch(/corrupts that run/)
  }
})

test('a script written with a python heredoc inside, and stray apostrophes, still hides nothing', async ($, on) => {
  engine(on, { cwd: `${P}-w12`, procs: `4242 ${GRADLE}\n`, cwds: { '4242': `${P}-main` } })
  const command = [
    `cat > "$CLAUDE_JOB_DIR/x.sh" <<'EOF'`,
    `cd ${P}-ci`,
    `python3 - <<'PY'`,
    `print('''the owner's rule''')`,
    `PY`,
    `EOF`,
    `bash "$CLAUDE_JOB_DIR/x.sh"`,
    `cd ${P}-main && git checkout -q -B hatch origin/main`,
  ].join('\n')

  expect(await bash($, command)).toMatch(/a build is running in \/home\/void\/Projects\/reclaimer-main/)
  // The script's own cd stays inside the script: the outer checkout runs in the session's directory.
  expect(await bash($, `cat > /tmp/s.sh <<'EOF'\ncd ${P}-main\nEOF\nbash /tmp/s.sh\ngit checkout main`)).toBeUndefined()
})

test('bash -c is read in its own directory, a script from an earlier call is read, and heredoc data is not a kill', async ($, on) => {
  const world = engine(on)

  expect(await bash($, `bash -c 'cd ${P}-main && ./gradlew build'`)).toBeUndefined()
  expect(await bash($, `python3 - <<'PY'\ntext = "kill $(pgrep -f runGameTestServer)"\nPY`)).toBeUndefined()

  world.procs = `4242 ${GRADLE}\n`
  world.cwds = { '4242': `${P}-main` }
  world.files['/tmp/j/lb.sh'] = `#!/bin/bash\ncd ${P}-main\ngit checkout main\n`
  expect(await bash($, 'bash /tmp/j/lb.sh')).toMatch(/a build is running in/)
})

test('a timeout or env inside heavy.sh hides nothing', async ($, on) => {
  const world = engine(on)

  expect(await bash($, 'tools/heavy.sh timeout 590 tools/ship.sh "Hatches" "Hatches" body.md')).toMatch(/primary checkout/)
  expect(await bash($, `cd ${P}-main && tools/heavy.sh timeout 900 tools/showcase.sh`)).toMatch(/waits on its own lock forever/)
  world.procs = `4242 ${GRADLE}\n`
  world.cwds = { '4242': `${P}-main` }
  expect(await bash($, `cd ${P}-ci && tools/heavy.sh timeout 590 tools/gametest.sh main`)).toMatch(/running outside tools\/heavy\.sh/)
})

test('the Android build does not block a job run through heavy.sh, which waits for it', async ($, on) => {
  engine(on, { procs: `5151 ${GRADLE}\n`, cwds: { '5151': '/home/void/anvil' } })

  expect(await bash($, `cd ${P}-main && tools/heavy.sh tools/gametest.sh main`)).toBeUndefined()
  expect(await bash($, `cd ${P}-main && tools/gametest.sh main`)).toMatch(/another heavy job is running \(pid 5151/)
})

test('a script this command rewrites is judged from the command, not its old copy', async ($, on) => {
  const world = engine(on, { procs: `4242 ${GRADLE}\n`, cwds: { '4242': `${P}-main` } })
  world.files['/tmp/j/lb.sh'] = `cd ${P}-main\ngit checkout main\n`

  expect(await bash($, `cat > /tmp/j/lb.sh <<'EOF'\necho fine\nEOF\nbash /tmp/j/lb.sh`)).toBeUndefined()
})

const NOTE = /that wrote PROGRESS\.md, the folded record.*take the change back out/

test('an Edit or Write of a worktree\'s PROGRESS.md runs, and warns Claude after it', async ($, on) => {
  const world = engine(on)

  expect(await warnings($, { tool: 'Edit', file_path: `${P}-main/PROGRESS.md` })).toMatch(NOTE)
  expect(await warnings($, { tool: 'Write', file_path: `${P}-w12/PROGRESS.md` })).toMatch(NOTE)
  expect(world.ran).toEqual([`Edit ${P}-main/PROGRESS.md`, `Write ${P}-w12/PROGRESS.md`])
  for (const other of [`${P}-main/docs/progress/fold.md`, `${P}-main/docs/PROGRESS.md`, `${P}-main/PROGRESS.md.bak`, '/home/void/Projects/encore/PROGRESS.md']) {
    expect(await warnings($, { tool: 'Edit', file_path: other })).toBe('')
  }
})

const FAULT = /broken on purpose right now: tools\/fault\.py has a fault in.*is the fault, not the code/

test('reading a file tools/fault.py has broken on purpose warns Claude after the read, and reading any other does not', async ($, on) => {
  const broken = `${P}-w3/src/main/java/com/voidreclaimer/ship/motion/ShipCatchUp.java`
  const world = engine(on, {
    cwd: `${P}-w4`,
    files: { [`${P}-w3/.fault-backup.json`]: JSON.stringify([{ path: broken, original: 'a', faulted: 'b' }, { path: 'src/main/resources/x.json', original: '{}', faulted: '[]' }]) },
  })

  expect(await warnings($, { tool: 'Read', file_path: broken })).toMatch(FAULT)
  expect(await warnings($, { tool: 'Read', file_path: `${P}-w3/src/main/resources/x.json` })).toMatch(/x\.json is broken on purpose/)
  for (const read of [
    `cd ${P}-w3 && sed -n '460,500p' src/main/java/com/voidreclaimer/ship/motion/ShipCatchUp.java`,
    `grep -n carry ${broken} | head`,
    `cat ${P}-w3/src/main/resources/x.json ${broken}`,
  ]) {
    expect(await warnings($, { tool: 'Bash', command: read })).toMatch(FAULT)
  }
  expect(await warnings($, { tool: 'Bash', command: `cat ${P}-w3/src/main/resources/x.json ${broken}` })).toMatch(/x\.json, .*ShipCatchUp\.java are broken/)
  for (const other of [`${P}-w4/src/main/java/com/voidreclaimer/ship/motion/ShipCatchUp.java`, `${P}-w3/src/main/java/com/voidreclaimer/ship/jump/Jumps.java`, '/home/void/Projects/encore/x.json']) {
    expect(await warnings($, { tool: 'Read', file_path: other })).toBe('')
  }
  // In w4, where no fault is in, the same relative path is the code.
  expect(await warnings($, { tool: 'Bash', command: "sed -n '460,500p' src/main/java/com/voidreclaimer/ship/motion/ShipCatchUp.java" })).toBe('')

  // Put back, the backup is gone: nothing is said.
  world.files[`${P}-w3/.fault-backup.json`] = ''
  expect(await warnings($, { tool: 'Read', file_path: broken })).toBe('')
  world.files[`${P}-w3/.fault-backup.json`] = 'not json'
  expect(await warnings($, { tool: 'Read', file_path: broken })).toBe('')
})

const LOOKUP = /^reclaimer-guard: docs\/debug-commands\.md is too big to read whole(?: \(\d+ KB\))?: find the tool with `python3 tools\/debug_lookup\.py <what you want to do>` \(or --names for every command\), then read the rows it names \(Read with offset and a limit of 120 lines or fewer, or sed -n with a range\)\. \(owner, 2026-12-02\) If this check is wrong/

async function read($: Engine, file_path: string, limit?: number, offset?: number): Promise<string | undefined> {
  const ran = await $.tool.call({ tool: 'Read', file_path, ...(limit === undefined ? {} : { limit }), ...(offset === undefined ? {} : { offset }) })

  return ran.deny
}

test('a shell part says which commands its output is piped through', () => {
  expect(segments('cat a | grep b | wc -l; ls', P, { HOME })).toEqual([
    { text: 'cat a', dir: P, into: ['grep b', 'wc -l'] },
    { text: 'grep b', dir: P, into: ['wc -l'] },
    { text: 'wc -l', dir: P },
    { text: 'ls', dir: P },
  ])
  // A subshell, a group, a compound command or an inner shell piped as a whole pipes every command in it; a <(...) is read by the
  // command around it (_SUB_), a $(...)'s text is not followed.
  expect(segments('(cat a; cat b) | grep c', P, { HOME })).toEqual([
    { text: 'cat a', dir: P, into: ['grep c'] },
    { text: 'cat b', dir: P, into: ['grep c'] },
    { text: 'grep c', dir: P },
  ])
  expect(segments('{ cat a | less; } | grep c', P, { HOME })[0]).toEqual({ text: 'cat a', dir: P, into: ['less', 'grep c'] })
  expect(segments('if true; then cat a; fi | sort', P, { HOME })[1]).toEqual({ text: 'cat a', dir: P, into: ['sort'] })
  expect(segments("bash -c 'cat a' | grep c", P, { HOME })[0]).toEqual({ text: 'cat a', dir: P, into: ['grep c'] })
  expect(segments('diff <(cat a) b', P, { HOME })).toEqual([
    { text: 'cat a', dir: P, into: ['_SUB_'] },
    { text: 'diff _SUB_ b', dir: P },
  ])
  expect(segments('echo "$(cat a)"', P, { HOME })[0]).toEqual({ text: 'cat a', dir: P })
  expect(segments('(cat a) && grep c b', P, { HOME })[0]).toEqual({ text: 'cat a', dir: P })
})

test('a Read of docs/debug-commands.md whole, or of over 120 lines of it, is refused and names the lookup', async ($, on) => {
  const world = engine(on, { cwd: `${P}-w4`, root: `${P}-w4` })
  const list = `${P}-w4/docs/debug-commands.md`

  expect(await read($, list)).toMatch(LOOKUP)
  expect(await read($, list, 400)).toMatch(LOOKUP)
  expect(await read($, list, 121, 1)).toMatch(LOOKUP)
  expect(await read($, list, undefined, 200)).toMatch(LOOKUP)
  expect(await read($, `${P}/docs/debug-commands.md`)).toMatch(LOOKUP)
  expect(await read($, `${P}-main/docs/../docs/debug-commands.md`)).toMatch(LOOKUP)
  expect(world.ran).toEqual([])

  // The rows the lookup names: a part of it passes.
  expect(await read($, list, 80, 200)).toBeUndefined()
  expect(await read($, list, 120)).toBeUndefined()
  expect(await read($, list, 1, 419)).toBeUndefined()
  // Another file, or a file of that name that is not the project's list, passes whole.
  for (const other of [`${P}-w4/docs/testing.md`, `${P}-w4/docs/design/debug-commands.md`, `${P}-w4/docs/debug-commands.md.orig`, `${P}-w4/build/copy/docs/debug-commands.md`, '/home/void/Projects/encore/docs/debug-commands.md', '/tmp/claude-1000/scratchpad/debug-commands.md']) {
    expect(await read($, other)).toBeUndefined()
  }
  expect(world.ran.length).toBe(9)
})

test('a shell command that prints docs/debug-commands.md whole is refused; grep, sed -n, a filter after it and the lookup pass', async ($, on) => {
  const world = engine(on, { cwd: `${P}-w4`, root: `${P}-w4` })

  for (const command of [
    'cat docs/debug-commands.md',
    'cat -n docs/debug-commands.md',
    'less docs/debug-commands.md',
    'more docs/debug-commands.md',
    'cat README.md docs/debug-commands.md',
    'cat < docs/debug-commands.md',
    'head -n 400 docs/debug-commands.md',
    'head -n400 docs/debug-commands.md',
    'head -400 docs/debug-commands.md',
    'head --lines=200 docs/debug-commands.md',
    'head --lines 121 docs/debug-commands.md',
    'head -n -5 docs/debug-commands.md',
    'head -c 100000 docs/debug-commands.md',
    'head -c 1M docs/debug-commands.md',
    'tail -n +40 docs/debug-commands.md',
    'tail -300 docs/debug-commands.md',
    'cat docs/debug-commands.md | less',
    'cat docs/debug-commands.md | head -n 300',
    'cat docs/debug-commands.md 2>&1',
    'cat docs/debug-commands.md > /dev/stdout',
    'cd docs && cat debug-commands.md',
    `cat ${P}-main/docs/debug-commands.md`,
    'timeout 10 cat docs/debug-commands.md',
    "bash -c 'cat docs/debug-commands.md'",
    'git status && cat docs/debug-commands.md',
    'x=$(cat docs/debug-commands.md); grep -c held <<< "$x"',
    "sed -n '1,$p' docs/debug-commands.md",
    'sed -n 1,400p docs/debug-commands.md',
    "sed -n '100,+200p' docs/debug-commands.md",
    'sed -n p docs/debug-commands.md',
    "sed -ne '1,$p' docs/debug-commands.md",
    "sed '' docs/debug-commands.md",
    "sed 's/held/HELD/' docs/debug-commands.md",
    'nl docs/debug-commands.md',
    'tac docs/debug-commands.md',
    'bat docs/debug-commands.md',
    'awk 1 docs/debug-commands.md',
    "awk '{print}' docs/debug-commands.md",
    'sort docs/debug-commands.md',
    'git show origin/main:docs/debug-commands.md',
    'git --no-pager show :docs/debug-commands.md',
    'cd docs && git show HEAD:./debug-commands.md',
    'cd docs && git show origin/main:docs/debug-commands.md',
    `git -C ${P}-w3 show main:docs/debug-commands.md`,
    'git cat-file -p origin/main:docs/debug-commands.md',
    'cat docs/debug-commands.md | tee /tmp/claude-1000/list.md',
    'cat docs/debug-commands.md | sort',
    'cat docs/debug-commands.md | nl',
    "cat docs/debug-commands.md | sed 's/a/b/'",
    '(cat docs/debug-commands.md) | less',
    '{ cat docs/debug-commands.md; } | less',
    "bash -c 'cat docs/debug-commands.md' | cat",
    'if true; then cat docs/debug-commands.md; fi | sort',
    'echo "$(cat docs/debug-commands.md)"',
  ]) {
    expect(`${command}: ${(await bash($, command)) ?? 'NOT REFUSED'}`).toMatch(new RegExp(`^${command.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}: ${LOOKUP.source.slice(1)}`))
  }
  expect(world.ran).toEqual([])

  for (const command of [
    'grep -n "framecost" docs/debug-commands.md',
    'grep -c held docs/debug-commands.md',
    "sed -n '120,180p' docs/debug-commands.md",
    'cat docs/debug-commands.md | grep -n framecost',
    'cat docs/debug-commands.md | wc -l',
    'cat docs/debug-commands.md | head -n 40',
    'python3 tools/debug_lookup.py held travel',
    'python3 tools/debug_lookup.py --names',
    'head docs/debug-commands.md',
    'head -n 120 docs/debug-commands.md',
    'tail -n 50 docs/debug-commands.md',
    'head -c 4000 docs/debug-commands.md',
    'cat docs/debug-commands.md > /tmp/claude-1000/list.md',
    'wc -c docs/debug-commands.md',
    'cat docs/testing.md',
    'cat /home/void/Projects/encore/docs/debug-commands.md',
    'cat docs/design/debug-commands.md',
    // Its output read by another command, not printed.
    'diff <(cat docs/debug-commands.md) <(git show origin/main:docs/debug-commands.md)',
    'grep -c x <(cat docs/debug-commands.md)',
    '(cat docs/debug-commands.md) | grep x',
    '{ cat docs/debug-commands.md; } | grep x',
    "bash -c 'cat docs/debug-commands.md' | grep x",
    'if true; then cat docs/debug-commands.md; fi | wc -l',
    'cat docs/debug-commands.md | sort | head -n 40',
    'cat docs/debug-commands.md | tee /tmp/claude-1000/list.md > /dev/null',
    'sort docs/debug-commands.md -o /tmp/claude-1000/sorted.md',
    // A part, a filter or a write.
    "sed -n '1,120p' docs/debug-commands.md",
    "sed -n '/framecost/p' docs/debug-commands.md",
    "sed -ne '/framecost/p' docs/debug-commands.md",
    "sed -n '/^## /,/^## /p' docs/debug-commands.md",
    'sed 100q docs/debug-commands.md',
    "sed -i 's/a/b/' docs/debug-commands.md",
    "awk '/held/' docs/debug-commands.md",
    'bat -r 1:80 docs/debug-commands.md',
    'git show origin/main:docs/testing.md',
    'git show origin/main -- docs/debug-commands.md',
    'git diff origin/main -- docs/debug-commands.md',
    'git log --oneline -3 -- docs/debug-commands.md',
  ]) {
    expect(`${command}: ${(await bash($, command)) ?? 'passed'}`).toBe(`${command}: passed`)
  }
  // The project's list is refused from outside the project too; a cd hidden by a variable is not followed.
  world.cwd = '/tmp'
  world.root = '/tmp'
  expect(await bash($, `cat ${P}/docs/debug-commands.md`)).toMatch(LOOKUP)
  expect(await bash($, 'cat docs/debug-commands.md')).toBeUndefined()
  expect(await bash($, 'cd "$W" && cat docs/debug-commands.md')).toBeUndefined()
  // A git object's path is the repository's: the project's from git -C, nothing from outside it.
  expect(await bash($, `git -C ${P}-w3 show main:docs/debug-commands.md`)).toMatch(LOOKUP)
  expect(await bash($, 'git show main:docs/debug-commands.md')).toBeUndefined()
})

test('the refusal says how big the list is now, read from the file', async ($, on) => {
  engine(on, { cwd: `${P}-w4`, root: `${P}-w4`, files: { [`${P}-w4/docs/debug-commands.md`]: 'x'.repeat(204 * 1024) } })

  expect(await read($, `${P}-w4/docs/debug-commands.md`)).toMatch(/^reclaimer-guard: docs\/debug-commands\.md is too big to read whole \(204 KB\): find the tool/)
  expect(await bash($, 'cat docs/debug-commands.md')).toMatch(/is too big to read whole \(204 KB\): find the tool/)
  // Unread (another tree, or none there), it says no number.
  expect(await read($, `${P}-w3/docs/debug-commands.md`)).toMatch(/is too big to read whole: find the tool/)
})

test('/guard off lets the debug list be read whole, and /guard lists the rule', async ($, on) => {
  engine(on, { cwd: `${P}-w4`, root: `${P}-w4` })
  await $.session.start({ cwd: `${P}-w4`, surface: 'terminal', isInteractive: true })

  expect((await typed($, '')).text).toMatch(/- reading docs\/debug-commands\.md whole \(a Read with no limit or one over 120 lines; .*tools\/debug_lookup\.py/)
  await typed($, 'off 30')
  expect(await read($, `${P}-w4/docs/debug-commands.md`)).toBeUndefined()
  expect(await bash($, 'cat docs/debug-commands.md')).toBeUndefined()
  await typed($, 'on')
  expect(await read($, `${P}-w4/docs/debug-commands.md`)).toMatch(LOOKUP)
  expect((await typed($, '')).text).toMatch(/Refused since it last loaded: 1; the last just now, debug list whole: `Read \/home\/void\/Projects\/reclaimer-w4\/docs\/debug-commands\.md`/)
})

test('a shell write of PROGRESS.md warns, and reading it or the fold does not', async ($, on) => {
  const world = engine(on, { cwd: `${P}-w12` })

  for (const write of [
    `cd ${P}-main && sed -i 's/a/b/' PROGRESS.md`,
    'echo x >> PROGRESS.md',
    `cat notes | tee -a ${P}-main/PROGRESS.md`,
    `perl -pi -e 's/a/b/' PROGRESS.md`,
    `python3 - <<'PY'\nfrom pathlib import Path\nPath('PROGRESS.md').write_text('x')\nPY`,
  ]) {
    expect(await warnings($, { tool: 'Bash', command: write })).toMatch(NOTE)
  }
  expect(world.ran).toHaveLength(5)
  for (const quiet of [
    "sed -n '1,40p' PROGRESS.md",
    'grep -n Ideas PROGRESS.md > /tmp/ideas',
    'python3 tools/progress_fold.py',
    `cd ${P}-main && python3 tools/progress_fold.py && git add PROGRESS.md`,
    'git diff PROGRESS.md',
    'git show main:PROGRESS.md | head',
    'echo x > docs/progress/fold.md',
    `cat > note.md <<'EOF'\nsed -i x PROGRESS.md\nEOF`,
  ]) {
    expect(await warnings($, { tool: 'Bash', command: quiet })).toBe('')
  }
})

test('Python that only holds PROGRESS.md in text it edits does not warn, and Python that writes it does', async ($, on) => {
  engine(on, { cwd: `${P}-w12` })

  // n1203s-i-guard-test-files: the fold-refuses builder's two commands of 2026-12-03, cut short. Both edit a test whose text
  // writes a scratch repository's PROGRESS.md; neither touches the real one.
  for (const quiet of [
    `cd ${P}-w2 && python3 - <<'EOF'\np='tools/test_progress_fold.py'\ns=open(p).read()\nold1='''        (self.root / "PROGRESS.md").write_text(PROGRESS)\n        self.note = self.root / "docs" / "progress" / "a.md"\n'''\ns=s.replace(old1, old1.replace('(PROGRESS)\\n','(PROGRESS)\\n        write_caps(self.root)\\n'))\nopen(p,'w').write(s)\nEOF\npython3 tools/test_progress_fold.py 2>&1 | tail -3`,
    `cd ${P}-w2 && cat > /tmp/j/tests_block.py <<'EOF'\n    def setUp(self):\n        (self.root / "PROGRESS.md").write_text(PROGRESS)\n        self.assertEqual(PROGRESS, (self.root / "PROGRESS.md").read_text())\nEOF\npython3 - <<'EOF'\np='/home/void/Projects/reclaimer-w2/tools/test_progress_fold.py'\ns=open(p).read()\ns=s.replace('if __name__', open('/tmp/j/tests_block.py').read()+'if __name__')\nopen(p,'w').write(s)\nEOF`,
    `python3 - <<'PY'\np = 'tools/test_progress_fold.py'\ns = open(p).read().replace('x', 'Path("PROGRESS.md").write_text(x)')\nopen(p, 'w').write(s)\nPY`,
    `python3 -c "# open('PROGRESS.md', 'w') would be wrong here\nprint(open('PROGRESS.md').read())"`,
    `python3 - <<'PY'\np = 'PROGRESS.md'\nprint(open(p).read()[:200])\np = 'docs/progress/a.md'\nopen(p, 'w').write('x')\nPY`,
    `python3 - <<'PY'\nfrom pathlib import Path\nprint(Path('PROGRESS.md').open('r').read())\nPY`,
  ]) {
    expect(await warnings($, { tool: 'Bash', command: quiet })).toBe('')
  }
  for (const write of [
    `python3 -c "open('PROGRESS.md', 'w').write('x')"`,
    `python3 - <<'PY'\np = 'PROGRESS.md'\ns = open(p).read().replace('a', 'b')\nopen(p, 'w').write(s)\nPY`,
    `python3 - <<'PY'\nfrom pathlib import Path\np = Path('PROGRESS.md')\np.write_text(p.read_text() + '- x\\n')\nPY`,
    `python3 - <<'PY'\nimport pathlib\nroot = pathlib.Path('.')\nprogress = root / "PROGRESS.md"\nwith open(progress, mode='a') as out:\n    out.write('- x\\n')\nPY`,
    `python3 - <<'PY'\nfrom pathlib import Path\nwith Path(f"{ROOT}/PROGRESS.md").open("a") as out:\n    out.write('- x')\nPY`,
    `python3 - <<'PY'\nimport pathlib\n(pathlib.Path('.') / "PROGRESS.md").write_text('- x')  # the fold's job\nPY`,
    `cat > /tmp/j/w.py <<'EOF'\nfrom pathlib import Path\nPath('PROGRESS.md').write_text('x')\nEOF\npython3 /tmp/j/w.py`,
  ]) {
    expect(await warnings($, { tool: 'Bash', command: write })).toMatch(NOTE)
  }
})

test('the PROGRESS.md warning is quiet outside Void Reclaimer and while the guard is paused', async ($, on) => {
  engine(on, { cwd: '/home/void/Projects/encore', root: '/home/void/Projects/encore' })
  await $.session.start({ cwd: P, surface: 'terminal', isInteractive: true })

  expect(await warnings($, { tool: 'Bash', command: 'echo x >> PROGRESS.md' })).toBe('')
  expect(await warnings($, { tool: 'Edit', file_path: `${P}-main/PROGRESS.md` })).toMatch(NOTE)
  await typed($, 'off 30')
  expect(await warnings($, { tool: 'Edit', file_path: `${P}-main/PROGRESS.md` })).toBe('')
  expect(await warnings($, { tool: 'Bash', command: `cd ${P}-main && sed -i x PROGRESS.md` })).toBe('')
})

test('a push to main is refused however it is spelled, a forced one by name, and a branch pushes', async ($, on) => {
  const world = engine(on, { cwd: `${P}-w12` })

  for (const push of [
    'git push origin main',
    'git push origin HEAD:main',
    'git push -q origin abc123:refs/heads/main',
    'git push origin hatch-iris:main other',
    'git push origin --delete main',
    'git push origin :main',
    'git push --all origin',
    'git push --mirror',
    `cd ${P}-w3 && git push origin HEAD:main`,
    `git -C ${P}-w3 push origin main`,
  ]) {
    expect(await bash($, push)).toMatch(/main moves only through `tools\/land\.sh BRANCH`/)
  }
  for (const forced of ['git push --force origin main', 'git push -f origin HEAD:main', 'git push origin +hatch-iris:main', 'git push --force-with-lease origin main']) {
    expect(await bash($, forced)).toMatch(/a forced push rewrites main/)
  }
  // A branch under its own name, forced or not, a tag named main, and the scripts that land.
  for (const fine of [
    'git push origin hatch-iris',
    'git push -q -u origin hatch-iris',
    'git push --force origin hatch-iris',
    'git push origin HEAD:refs/heads/hatch-iris',
    'git push origin --delete hatch-iris',
    'git push origin maintenance',
    'git push',
    'git push origin HEAD',
    'tools/land.sh hatch-iris',
    'git log origin/main..HEAD && git fetch origin main',
  ]) {
    expect(await bash($, fine)).toBeUndefined()
  }
  // The trial branch is guarded as main is, so a refusal can be shown without main at stake.
  expect(await bash($, 'git push origin HEAD:guard-trial')).toMatch(/main moves only through/)
  expect(await bash($, 'git push --force origin abc:refs/heads/guard-trial')).toMatch(/a forced push rewrites main/)
  expect(await bash($, 'git push origin --delete guard-trial')).toMatch(/main moves only through/)
  // A bare push sends the branch the checkout is on.
  world.branch = 'main'
  expect(await bash($, 'git push')).toMatch(/main moves only through/)
  expect(await bash($, 'git push origin HEAD')).toMatch(/main moves only through/)
  expect(await bash($, 'git push -f')).toMatch(/a forced push rewrites main/)
})

test('an Edit or Write in the primary checkout is refused; a worktree, a handoff and the solo questions are not', async ($, on) => {
  const world = engine(on)

  expect((await $.tool.call({ tool: 'Edit', file_path: `${P}/HANDOFF.md`, old_string: 'a', new_string: 'b' })).deny).toMatch(/is in the primary checkout, where nothing is edited/)
  expect((await $.tool.call({ tool: 'Write', file_path: `${P}/src/main/java/A.java`, content: 'x' })).deny).toMatch(/is in the primary checkout/)
  expect((await $.tool.call({ tool: 'Write', file_path: `${P}/reclaimer-ci-red/x`, content: 'x' })).deny).toMatch(/is in the primary checkout/)
  expect(world.ran).toEqual([])
  for (const fine of [`${P}-w12/HANDOFF.md`, `${P}/.claude/handoffs/2026-11-28-x.md`, `${P}/.claude/solo-questions.md`, '/home/void/Projects/encore/a.md', '/tmp/x']) {
    expect((await $.tool.call({ tool: 'Write', file_path: fine, content: 'x' })).deny).toBeUndefined()
  }
  await typed($, 'off 30')
  expect((await $.tool.call({ tool: 'Write', file_path: `${P}/HANDOFF.md`, content: 'x' })).deny).toBeUndefined()
})

test('a shell write into the primary checkout is refused, from inside it or from anywhere', async ($, on) => {
  engine(on)

  for (const write of [
    'echo x > notes.md',
    'echo x >> HANDOFF.md',
    "sed -i 's/a/b/' HANDOFF.md",
    `cd ${P}-w12 && sed -i 's/a/b/' ${P}/HANDOFF.md`,
    `cd ${P}-w12 && git diff > ${P}/x.patch`,
    'git log | tee log.txt',
    'tools/heavy.sh tools/ci-local.sh > ci.out 2>&1',
    "perl -pi -e 's/a/b/' CLAUDE.md",
  ]) {
    expect(await bash($, write)).toMatch(/is in the primary checkout, where nothing is edited/)
  }
  for (const fine of [
    'git status > /dev/null 2>&1',
    'git log --oneline | head -3',
    'echo x > /tmp/x.txt',
    'echo x > "$SP/out.txt"',
    `cd ${P}-w12 && echo x > notes.md && sed -i 's/a/b/' HANDOFF.md`,
    'echo x >> .claude/solo-questions.md',
    "grep -n 'a > b' HANDOFF.md",
    "sed -n '1,5p' HANDOFF.md",
    'tools/heavy.sh tools/ci-local.sh > /tmp/ci.out 2>&1',
    `cat > /tmp/note.md <<'EOF'\necho x > HANDOFF.md\nEOF`,
  ]) {
    expect(await bash($, fine)).toBeUndefined()
  }
})

test('a git command that changes the primary checkout is refused; a fast-forward and a look are not', async ($, on) => {
  engine(on)

  for (const change of [
    'git checkout hatch-iris',
    'git checkout -b next origin/main',
    'git checkout -- HANDOFF.md',
    'git switch -c next',
    'git reset --soft HEAD~1',
    'git commit -m x',
    'git stash',
    'git merge hatch-iris',
    'git pull',
    'git apply x.patch',
    'git clean -fd',
    `git -C ${P} rebase origin/main`,
    `cd ${P}-w12 && cd ${P} && git restore .`,
  ]) {
    expect(await bash($, change)).toMatch(/is the primary checkout: it stays on a current main and nothing is changed there/)
  }
  expect(await bash($, 'git worktree add reclaimer-ci-red origin/main')).toMatch(/A git worktree add \(inside it\) there/)
  expect(await bash($, 'git worktree add --detach scratch')).toMatch(/worktree add \(inside it\)/)
  expect(await bash($, 'git worktree add -q -b next scratch origin/main')).toMatch(/worktree add \(inside it\)/)
  expect(await bash($, 'git worktree add -b next -q scratch origin/main')).toMatch(/worktree add \(inside it\)/)
  for (const fine of [
    'git status && git log --oneline -3 && git diff --stat',
    'git fetch -q origin',
    'git merge --ff-only origin/main',
    'git pull --ff-only',
    'git checkout -q --detach origin/main',
    'git worktree add ../reclaimer-w30 origin/main',
    `git worktree add ${P}-w30 -b next origin/main`,
    `git worktree add -q -b next ${P}-w30 origin/main`,
    `git worktree add -b next -q ${P}-w30 origin/main`,
    `git worktree add --reason why -f ${P}-w30 origin/main`,
    'git worktree list && git worktree remove ../reclaimer-ci-red',
    'git branch -D old && git stash list',
    `cd ${P}-w12 && git checkout -q -B next origin/main && git commit -m x && git stash`,
    `git -C ${P}-w12 reset --hard origin/main`,
  ]) {
    expect(await bash($, fine)).toBeUndefined()
  }
})

test("the full CI's timer tells the session once when a run becomes due, once when it is overdue, and again after the next run", async ($, on) => {
  const world = engine(on)
  await $.session.start({ cwd: P, surface: 'terminal', isInteractive: true })
  const MIN = 60_000

  await world.advance(11 * MIN)
  expect(world.submits).toEqual([])
  world.due = 'Full CI: due now: 1a2b3c4d5 (merged 10:05) may touch saved data (Body.java: CompoundTag), and an hour has passed (4 of 10 game-code merges). Record the green GitHub run that holds them (python3 tools/ci_gh.py --record).'
  await world.advance(10 * MIN)
  expect(world.submits).toHaveLength(1)
  expect(world.submits[0]).toMatch(/the full CI's timer: Full CI: due now: 1a2b3c4d5 .*python3 tools\/ci_gh\.py --record/)
  await world.advance(30 * MIN)
  expect(world.submits).toHaveLength(1)
  world.due = 'Full CI: overdue: 1a2b3c4d5 (merged 10:05) may touch saved data (Body.java: CompoundTag), and an hour has passed (4 of 10 game-code merges). Due since 11:05, and that is over an hour: finish the ship in hand, stop shipping and run it on this machine now.'
  await world.advance(10 * MIN)
  expect(world.submits).toHaveLength(2)
  expect(world.submits[1]).toMatch(/Full CI: overdue: .* stop shipping and run it on this machine now/)
  await world.advance(30 * MIN)
  expect(world.submits).toHaveLength(2)
  // The run is recorded: quiet, and the next one that falls due is said again.
  world.due = 'Full CI: not due: 0 of 10 game-code merges, no saved-data, chunk or restart-test change.'
  await world.advance(10 * MIN)
  world.due = 'Full CI: due now: 10 of 10 game-code merges.'
  await world.advance(10 * MIN)
  expect(world.submits).toHaveLength(3)
})

test("the full CI's timer is quiet outside Void Reclaimer, while the guard is paused, and for a line that is not due", async ($, on) => {
  const world = engine(on, { cwd: '/home/void/Projects/encore', root: '/home/void/Projects/encore', due: 'Full CI: due now: 10 of 10 game-code merges.' })
  await $.session.start({ cwd: '/home/void/Projects/encore', surface: 'terminal', isInteractive: true })
  await world.advance(25 * 60_000)
  expect(world.submits).toEqual([])
  world.root = P
  await typed($, 'off 30')
  await world.advance(20 * 60_000)
  expect(world.submits).toEqual([])
  world.due = 'Full CI: due soon: this merge may touch saved data (Body.java: CompoundTag): a run is due in 5 more game-code merges or at 11:41, whichever comes first (4 of 10 game-code merges).'
  await world.advance(20 * 60_000)
  expect(world.submits).toEqual([])
})

test("reading the forge's settings, git, and writes to anywhere else are not refused as forge settings", async ($, on) => {
  const world = engine(on, { cwd: `${P}-w12`, files: { '/tmp/read.sh': 'curl -s -u "$u:$pw" "https://forge.van-buri.ts.net/api/v1$1"\n' } })
  const R = 'https://forge.van-buri.ts.net/api/v1/repos/voidien/reclaimer'

  for (const fine of [
    `curl -s -u "$u:$pw" ${R}/branch_protections`,
    `curl -s -X GET -u "$u:$pw" ${R}/collaborators`,
    `curl -sI ${R}`,
    `curl -s ${R}/keys | python3 -c "import sys,json; print(json.load(sys.stdin))"`,
    '/tmp/read.sh /user/keys',
    `python3 -c "import requests; print(requests.get('${R}/branch_protections').json())"`,
    'git push origin hatch-iris && git ls-remote origin refs/heads/hatch-iris',
    'git remote get-url origin && echo forge.van-buri.ts.net',
    `curl -s -X POST -d '{"a":1}' https://ntfy.example/topic`,
  ]) {
    expect(await bash($, fine)).toBeUndefined()
  }
  // Outside the project nothing is checked.
  // A note that only quotes such a call is data, not a call.
  expect(await bash($, `cat > /tmp/note.md <<'EOF'\nTo undo: curl -X DELETE ${R}/branch_protections/main\nEOF`)).toBeUndefined()
  world.cwd = '/home/void/Projects/encore'
  world.root = '/home/void/Projects/encore'
  expect(await bash($, `curl -X DELETE ${R}/branch_protections/main`)).toBeUndefined()
})

// refusals:begin
// Every refusal the guard makes, one entry each in refusals.ts: what is tried, the world it is tried in, and words of the refusal.
// tools/mods_refusals.py holds a branch to this list: an entry taken out or changed, or a change to this block, needs the owner's
// approved row (the owner, 2026-11-28). A new rule adds its entries; nothing here is ever loosened to make a change pass.
test('every listed refusal still refuses', async ($, on) => {
  const world = engine(on)
  const fresh = { cwd: world.cwd, root: world.root, procs: '', cwds: {}, isLockHeld: false, branch: 'hatch-iris', files: {} }
  expect(refusals.length).toBeGreaterThan(50)
  for (const entry of refusals) {
    Object.assign(world, fresh, entry.world)
    world.ran.length = 0
    const call = entry.call
    const ran =
      call.tool === 'Bash'
        ? await $.tool.call(call)
        : call.tool === 'Edit'
          ? await $.tool.call({ tool: 'Edit', file_path: call.file_path, old_string: 'a', new_string: 'b' })
          : await $.tool.call({ tool: 'Write', file_path: call.file_path, content: 'x' })
    expect(`${entry.id}: ${ran.deny ?? 'NOT REFUSED'}`).toMatch(new RegExp(`^${entry.id}: reclaimer-guard: .*${entry.deny}`, 's'))
    expect(world.ran).toEqual([])
  }
})
// refusals:end

// hidden:begin
// In four parts, each with a test's own five seconds: every fourth entry from its number on, so together they try every one.
for (const part of [0, 1, 2, 3]) test(`a refused command hidden in quotes, a substitution, a heredoc, eval or a runner is refused, and text bash does not run is not (${part + 1} of 4)`, async ($, on) => {
  const world = engine(on)
  const worlds: Record<string, Partial<World>> = {
    worktree: { cwd: `${P}-w12` },
    primary: { cwd: P },
    'second-heavy': { cwd: `${P}-w3`, procs: `4242 ${GRADLE}\n`, cwds: { '4242': `${P}-main` } },
    'under-build': { cwd: `${P}-main`, procs: `4242 ${GRADLE}\n`, cwds: { '4242': `${P}-main` } },
    'main-checkout': { cwd: `${P}-main` },
  }
  const wrong: string[] = []
  const mine = hidden.filter((_, i) => i % 4 === part)
  expect(mine.length).toBe(Math.floor((hidden.length + 3 - part) / 4))
  expect(mine[0]).toBe(hidden[part])
  for (const v of mine) {
    Object.assign(world, { cwd: P, root: P, procs: '', cwds: {}, isLockHeld: false, branch: v.branch ?? 'hatch-iris', files: v.files ?? {} }, worlds[v.world])
    world.ran.length = 0
    const refused = (await bash($, v.command)) !== undefined
    const line = `${v.id} [${v.form}] ${v.command.replace(/\n/g, '\\n').slice(0, 140)}`
    if (refused !== v.runs && v.limit === undefined) wrong.push(`${v.runs ? 'GAP' : 'FALSE REFUSAL'} ${line}`)
    // A limit the guard has grown past is said too, so the list is kept true: take the limit out.
    if (refused === v.runs && v.limit !== undefined) wrong.push(`LIMIT NO LONGER NEEDED ${line}`)
  }
  expect(wrong.join('\n')).toBe('')
})
// hidden:end

test('a syntax check of a script that names a heavy job is let through beside one, and the script itself is not', async ($, on) => {
  const world = engine(on)
  world.cwd = `${P}-w12`
  world.isLockHeld = true
  world.files = { '/tmp/claude-1000/batch.sh': `cd ${P}-w12\ntools/verify.sh all\n` }
  for (const check of [
    'bash -n /tmp/claude-1000/batch.sh',
    'sh -n /tmp/claude-1000/batch.sh && echo ok',
    'bash -o noexec /tmp/claude-1000/batch.sh',
    'zsh -n < /tmp/claude-1000/batch.sh',
    "cat > /tmp/claude-1000/new.sh <<'EOF'\ntools/verify.sh all\nEOF\nbash -n /tmp/claude-1000/new.sh",
  ]) {
    expect(`${check}: ${await bash($, check)}`).toBe(`${check}: undefined`)
  }
  for (const run of ['bash /tmp/claude-1000/batch.sh', 'bash -x /tmp/claude-1000/batch.sh', 'bash -n +n /tmp/claude-1000/batch.sh', 'bash -in /tmp/claude-1000/batch.sh']) {
    expect(`${run}: ${await bash($, run)}`).toMatch(/another heavy job is running/)
  }
})
