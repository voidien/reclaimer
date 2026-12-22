import type { EngineInterface, PluginOptions, Register, ToolCallResult } from 'claude-code'

import { codeOutsideStrings, interpreterCode, interpreterFile, resolvePath, runnableText, segments, shellInvocation, shellStringsIn, splitCommands, stripped, tokens, unquote, unquoteShell } from './shell'
import type { Env, Segment } from './shell'

type Engine = EngineInterface
type Settings = { primary: string; lock: string; forge: string }
type Proc = { pid: number; command: string; cwd: string }
type Refusal = { at: number; rule: string; command: string }
type Verdict = { rule: string; reason: string }
type Heavy = { isHeavy: boolean; isWrapped: boolean; isSelfLocking: boolean; isLight: boolean; inner: string }

const MINUTE = 60_000
const SCRIPTS = 'verify|ci-local|gametest|land|ship|restart-test|showcase'
// A heavy job by its command word: what the segment runs, not what it mentions.
const HEAVY_WORD = new RegExp(String.raw`^(?:(?:bash|sh)\s+)?(?:\S*/)?(?:gradlew(?=\s|$)|tools/(?:${SCRIPTS})\.sh(?=\s|$)|quick\.sh\s+start\b)`)
const GRADLE_QUERY = /^(?:(?:bash|sh)\s+)?(?:\S*\/)?gradlew\s+(?:-\S+\s+)*--?(stop|status|version|help|v)\b/
// showcase.sh takes the heavy lock itself: inside heavy.sh it waits on itself.
const SELF_LOCKING = /^(?:(?:bash|sh)\s+)?(?:\S*\/)?tools\/showcase\.sh(?=\s|$)/
// tools/ship.sh --precheck runs only the light steps of a ship (its fastTest through tools/light.sh), so it is no clash with a heavy
// job (n1209m-guard-precheck). It is still a heavy job for the primary checkout's rule: it commits and merges main.
const SHIP_WORD = /^(?:(?:bash|sh)\s+)?(?:\S*\/)?tools\/ship\.sh(?=\s|$)/
// tools/verify.sh tools runs every tool's own test and no build, datagen or game, so it is no clash either (guard-tool-tests, the owner's
// "Yes, let that one through" of 2026-12-22). It stays a heavy job for the primary checkout's rule, as every verify is.
const VERIFY_WORD = /^(?:(?:bash|sh)\s+)?(?:\S*\/)?tools\/verify\.sh(?=\s|$)/
const WRAPPER = /^(?:(?:bash|sh)\s+)?(?:\S*\/)?heavy\.sh\s+([\s\S]*)$/
const SCRIPT_ARG = new RegExp(`(^|/)tools/(${SCRIPTS})\\.sh$`)
const PROC_PATTERN = `GradleWrapperMain|devlaunch|BootstrapLauncher|tools/(${SCRIPTS})\\.sh`
const PAUSE_KEY = 'pausedUntil'
// The full CI's timer: how often the due line is asked for, and what was last said about it (shared by every session).
const CI_EVERY = 10 * MINUTE
const CI_SAID = 'ciSaid'
const ASIDE = 'If this check is wrong, tell the owner: /guard off pauses it.'
const MAX_SCRIPT_BYTES = 200_000
// A shell write into a file named PROGRESS.md: sed -i or perl -i on it, or a redirect or tee into it.
// tools/progress_fold.py, the one script that may write it, does so from inside, so its command matches none.
const PROGRESS_SHELL_WRITE =
  /(?:\bsed\s+(?:-\S+\s+)*-i\S*|\bperl\s+-\S*i\S*)\s[^|;&]*PROGRESS\.md(?![\w.])|(?:>>?|\btee\s+(?:-a\s+)?)\s*['"]?[^\s'"|;&]*PROGRESS\.md(?![\w.])/
// Python writing it: read from the code an interpreter runs (interpreterCode: python3 -c, a heredoc python3 reads, a .py written
// and run), with comments and quoted text taken out (codeOutsideStrings). Read from the whole command, it took a heredoc that
// edits tools/test_progress_fold.py, whose replacement text holds (self.root / "PROGRESS.md").write_text(...), and a cat > x.py
// of such text, for writes of PROGRESS.md (n1203s-i-guard-test-files).
const PROGRESS_PY_WRITE =
  /PROGRESS\.md['"]\)?\.(?:write_text|write_bytes)\(|PROGRESS\.md['"]\)?\.open\(\s*(?:mode\s*=\s*)?['"][rbt]*[wax+]|open\([^)]*PROGRESS\.md['"]\s*,\s*(?:mode\s*=\s*)?['"][rbt]*[wax+]/
// A NAME bound to a path ending in PROGRESS.md (p = 'PROGRESS.md', p = Path("x/PROGRESS.md"), p = root / "PROGRESS.md").
const PROGRESS_PATH_BINDING = /^[ \t]*([A-Za-z_]\w*)[ \t]*=[ \t]*([^\n=][^\n]*)$/gm
const PROGRESS_PATH_VALUE = /^(?:(?:pathlib\.)?Path\(\s*)?(?:[\w.()]+\s*\/\s*)*[rbfuRBFU]{0,2}(['"])(?:[^'"\n]*\/)?PROGRESS\.md\1\s*\)?$/
const PROGRESS_NOTE =
  'reclaimer-guard: that wrote PROGRESS.md, the folded record, which a PR does not edit (CLAUDE.md, the owner\'s standing rules, "Docs"; docs/progress/README.md). ' +
  'What a PR finished goes in a new docs/progress/<slug>.md; an idea or an unattended default goes under `## Ideas for the owner` or `## Decisions pending (for the owner)` in that file, and the fold moves it into PROGRESS.md\'s lists. ' +
  'Only `python3 tools/progress_fold.py` writes PROGRESS.md, in a docs-only PR at the end of a session. Unless this is that fold or the owner asked for the edit, take the change back out and put it in a docs/progress file.'

// What tools/fault.py writes in a worktree before it breaks a file on purpose for a check, and removes once it has put it back
// (n1129d-fault-marker): a list of { path, original, faulted }.
const FAULT_BACKUP = '.fault-backup.json'
// The most worktrees one call's reads are looked up in.
const MOST_FAULT_TREES = 4

// docs/debug-commands.md lists every debug tool and is too big to read whole: an agent asks the lookup for the tool it needs and
// reads the rows it names (the owner, 2026-12-02: "so they don't have to keep the entire thing and miss out").
const DEBUG_LIST = 'docs/debug-commands.md'
// The most lines a Read of it, or a head or tail, may take; and the most bytes a head -c or tail -c may.
const MOST_DEBUG_LINES = 120
const MOST_DEBUG_BYTES = 16_000

// The reason a whole read of the list is refused, with the list's size as it is now (read from the file, so it never goes stale).
async function debugListNote($: Engine, path: string): Promise<string> {
  const text = await $.fs.read(path).catch(() => null)
  const size = typeof text === 'string' && text !== '' ? ` (${Math.max(1, Math.round(text.length / 1024))} KB)` : ''

  return (
    `${DEBUG_LIST} is too big to read whole${size}: find the tool with \`python3 tools/debug_lookup.py <what you want to do>\` (or --names for every command), ` +
    `then read the rows it names (Read with offset and a limit of ${MOST_DEBUG_LINES} lines or fewer, or sed -n with a range). (owner, 2026-12-02)`
  )
}

// The module's own memory: lost on a reload, which is fine for a log.
let refusals: Refusal[] = []

function settingsFrom(options: PluginOptions): Settings {
  const text = (value: unknown, fallback: string) =>
    typeof value === 'string' && value.trim() !== '' ? value.trim().replace(/\/+$/, '') : fallback

  return {
    primary: text(options.primary, '/home/void/Projects/reclaimer'),
    lock: text(options.lock, '/tmp/void-reclaimer-heavy.lock'),
    forge: text(options.forge, 'forge.van-buri.ts.net'),
  }
}

function escape(text: string): string {
  return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

// The worktree a directory is in: the primary checkout or a sibling <primary>-<name>.
export function worktreeOf(dir: string, primary: string): string | null {
  if (dir === '?') return null
  const found = new RegExp(`^${escape(primary)}(-[^/]+)?(?=/|$)`).exec(dir)

  return found === null ? null : found[0]
}

export function heavyOf(text: string): Heavy {
  const wrapped = WRAPPER.exec(text)
  // heavy.sh's own command, past any `timeout 590` or `env` in front of it.
  const inner = wrapped === null ? text : stripped((wrapped[1] ?? '').trim())

  return {
    isHeavy: HEAVY_WORD.test(inner) && !GRADLE_QUERY.test(inner),
    isWrapped: wrapped !== null,
    isSelfLocking: SELF_LOCKING.test(inner),
    isLight: isShipPrecheck(inner) || isToolTests(inner),
    inner,
  }
}

// Whether ship.sh, given these arguments, reads --precheck as its flag: its own loop, which takes --faults FILE and --precheck from
// the front while more than three arguments are left, then wants exactly three (a --precheck after them, or one of only three
// arguments, is a commit subject, and the ship runs whole).
export function shipArgsArePrecheck(args: readonly string[]): boolean {
  let rest = [...args]
  let isPrecheck = false
  while (rest.length > 3) {
    if (rest[0] === '--faults') rest = rest.slice(2)
    else if (rest[0] === '--precheck') {
      isPrecheck = true
      rest = rest.slice(1)
    } else break
  }

  return isPrecheck && rest.length === 3
}

// A word whose count of arguments the guard can be sure of: anything outside quotes that the shell expands, splits or redirects
// ($, a glob, a brace, a backtick, a redirection, a backslash) leaves it unsure, and unsure is heavy; so does a substitution, which
// the segment's text holds as _SUB_ (or _ARITH_), quoted or not.
function isPlainWord(word: string): boolean {
  return !/_SUB_|_ARITH_/.test(word) && !/[$`*?[\]{}<>&|;()~\\]/.test(word.replace(/'[^']*'|"(?:[^"\\$`]|\\.)*"/g, ''))
}

// The arguments a segment gives the script `word` finds at its start, past a redirection or two at the end; null when it runs another
// command, or when any of them is a word the guard can't be sure of.
function plainArguments(text: string, word: RegExp): string[] | null {
  const found = word.exec(text)
  if (found === null) return null
  const words = tokens(text.slice(found[0].length))
  for (;;) {
    const last = words[words.length - 1] ?? ''
    const before = words[words.length - 2] ?? ''
    if (/^\d*>&(?:\d+|-)$/.test(last) || /^(?:\d*|&)>>?[\w./-]+$/.test(last)) words.pop()
    else if (/^(?:\d*|&)>>?$/.test(before) && /^[\w./-]+$/.test(last)) words.splice(-2)
    else break
  }

  return words.every(isPlainWord) ? words.map(unquoteShell) : null
}

// Whether a command (heavy.sh's inner one, or a segment) is `tools/ship.sh --precheck ...` as ship.sh reads it: the words after the
// script must all be plain, or it counts as the heavy ship it may be.
export function isShipPrecheck(text: string): boolean {
  const args = plainArguments(text, SHIP_WORD)

  return args !== null && shipArgsArePrecheck(args)
}

// Whether verify.sh, given these arguments, runs the tool tests alone: its mode is its first argument, and with a second one the guard
// is not sure what was meant.
export function verifyArgsAreToolTests(args: readonly string[]): boolean {
  return args.length === 1 && args[0] === 'tools'
}

// Whether a command is `tools/verify.sh tools`, and nothing after it but a redirection.
export function isToolTests(text: string): boolean {
  const args = plainArguments(text, VERIFY_WORD)

  return args !== null && verifyArgsAreToolTests(args)
}

// Whether a running process is a ship's precheck, a run of the tool tests, or a job one started (the precheck's fastTest): its own command
// line, or that of a parent up to four levels, is `bash tools/ship.sh --precheck ...` or `bash tools/verify.sh tools` as /proc reads it,
// each argument whole. Unreadable is neither.
async function isLightJob($: Engine, pid: number): Promise<boolean> {
  let at = pid
  for (let level = 0; level < 5 && at > 1; level += 1) {
    const argv = await $.process
      .run(['cat', `/proc/${at}/cmdline`], { timeoutMs: 5_000 })
      .then(
        r => r.stdout.split('\0').filter((word, i, all) => word !== '' || i < all.length - 1),
        () => [] as string[],
      )
    const script = argv.findIndex(word => /(?:^|\/)tools\/(?:ship|verify)\.sh$/.test(word))
    const exe = (argv[0] ?? '').split('/').pop() ?? ''
    const isLight = (argv[script] ?? '').endsWith('ship.sh') ? shipArgsArePrecheck : verifyArgsAreToolTests
    if ((script === 0 || (script === 1 && /^(?:bash|sh)$/.test(exe))) && isLight(argv.slice(script + 1))) return true
    const stat = await $.process.run(['cat', `/proc/${at}/stat`], { timeoutMs: 5_000 }).then(
      r => r.stdout,
      () => '',
    )
    // The parent's pid is the second field after the last ), which closes the process's name.
    const parent = Number(/^[\s\S]*\)\s+\S+\s+(\d+)/.exec(stat)?.[1] ?? 0)
    if (!(parent > 0) || parent === at) return false
    at = parent
  }

  return false
}

// git's subcommand and what follows it, past `-C dir`, `-c key=value` and `--flags`.
function gitParts(text: string): { sub: string; rest: string } | null {
  // Its options come first: -C DIR, -c KEY=VALUE, --git-dir DIR (or =DIR) and the like, and one-letter flags such as -P.
  const found = /^git((?:\s+(?:-[Cc]\s+(?:'[^']*'|"[^"]*"|\S+)|--(?:git-dir|work-tree|namespace|exec-path|super-prefix|config-env)\s+(?!-)\S+|--\S+|-[a-zA-Z]))*)\s+([a-z][\w-]*)(.*)$/s.exec(text)

  return found === null ? null : { sub: found[2] ?? '', rest: found[3] ?? '' }
}

// Whether a git command changes the files in the working tree.
export function touchesWorkTree(text: string): string | null {
  const git = gitParts(text)
  if (git === null) return null
  const { sub, rest } = git
  switch (sub) {
    case 'checkout':
      return /^\s+(-[bB]\s+\S+\s*|--help\s*)$/.test(rest) ? null : sub
    case 'switch':
      return /^\s+(-[cC]\s+\S+\s*|--help\s*)$/.test(rest) ? null : sub
    case 'stash':
      return /^\s+(list|show|drop|clear)\b/.test(rest) ? null : sub
    case 'reset':
      return /\s--(hard|merge|keep)\b/.test(rest) ? sub : null
    case 'restore':
      return /\s(--staged|-S)\b/.test(rest) && !/\s(--worktree|-W)\b/.test(rest) ? null : sub
    case 'rebase':
    case 'merge':
    case 'pull':
    case 'cherry-pick':
    case 'am':
    case 'revert':
    case 'clean':
      return sub
    case 'bisect':
      return /^\s+(log|view|visualize|help|terms)\b/.test(rest) ? null : sub
    default:
      return null
  }
}

// The gh calls that only read (the owner, 2026-12-09, row n1209a-github-guard): GitHub is a mirror the forge pushes to, and its
// Actions run the CI, so a session may read runs, workflows and the API; anything that writes there stays refused.
const GH_READS: Record<string, string[]> = { run: ['list', 'view', 'watch', 'download'], workflow: ['list', 'view'], auth: ['status'] }

function isGhRead(text: string): boolean {
  const m = /^gh\s+(\S+)(?:\s+(\S+))?/.exec(text)
  if (m === null) return false
  const [, sub, verb] = m
  if (sub === 'api') {
    // gh api sends a POST once it is given a field or a body, unless the method is named GET.
    const method = /(^|\s)(-X|--method)(\s+|=)['"]?(\w+)/.exec(text)
    if (method !== null) return method[4].toUpperCase() === 'GET'
    return !/(^|\s)(-f|-F|--field|--raw-field|--input)(\s|=|$)/.test(text)
  }
  return verb !== undefined && (GH_READS[sub] ?? []).includes(verb)
}

// The one GitHub write a session may make (the owner, 2026-12-09, row n1209l-da-guard-gh-workflow-run: the full CI runs on the mirror's
// Actions): start the Build workflow on main, with a batch-order seed at most. Any other workflow, ref, field, flag or word stays refused.
const DISPATCH_FIELDS = ['-f', '-F', '--field', '--raw-field']

function isBuildDispatch(text: string): boolean {
  const m = /^gh\s+workflow\s+run\s+(.*)$/.exec(text.trim())
  if (m === null) return false
  const words = m[1].split(/\s+/).filter((w) => w !== '').map((w) => w.replace(/^(['"])(.*)\1$/, '$2'))
  let workflow = false
  for (let i = 0; i < words.length; i++) {
    const flag = /^(-R|--repo|-r|--ref|-f|-F|--field|--raw-field)(?:=(.*))?$/.exec(words[i])
    if (flag === null) {
      if (workflow || !['build.yml', 'Build'].includes(words[i])) return false
      workflow = true
      continue
    }
    const value = flag[2] ?? words[++i]
    if (value === undefined) return false
    if ((flag[1] === '-R' || flag[1] === '--repo') && value !== 'voidien/reclaimer') return false
    if ((flag[1] === '-r' || flag[1] === '--ref') && value !== 'main') return false
    if (DISPATCH_FIELDS.includes(flag[1]) && !/^seed=\d{1,18}$/.test(value)) return false
  }
  return workflow
}

function callsGitHub(text: string): boolean {
  if (/^gh(\s|$)/.test(text)) return !isGhRead(text) && !isBuildDispatch(text)
  const git = gitParts(text)
  if (git === null) return false
  if (['push', 'fetch', 'pull', 'clone', 'ls-remote'].includes(git.sub)) return /(^|\s)['"]?(github(\s|$)|\S*github\.com[:/])/.test(git.rest)

  return git.sub === 'remote' && /^\s+(add|set-url)\b.*github\.com/.test(git.rest)
}

type Push = { targets: string[]; isForce: boolean; isAll: boolean; isBare: boolean }

// A `git push` read as where it writes: the names after the colon of each refspec (or the bare names, which --delete removes too).
// isBare: no refspec, or HEAD, so git pushes the branch the checkout is on.
export function pushOf(text: string): Push | null {
  const git = gitParts(text)
  if (git === null || git.sub !== 'push') return null
  const words = git.rest.trim().split(/\s+/).filter(word => word !== '').map(unquote)
  const flags = words.filter(word => word.startsWith('-'))
  const refspecs = words.filter(word => !word.startsWith('-')).slice(1)
  const bare = refspecs.map(spec => spec.replace(/^\+/, ''))

  return {
    targets: bare.map(spec => (spec.includes(':') ? spec.slice(spec.lastIndexOf(':') + 1) : spec)),
    isForce: flags.some(flag => /^--force(-with-lease|-if-includes)?(=|$)/.test(flag) || /^-[a-zA-Z]*f/.test(flag)) || refspecs.some(spec => spec.startsWith('+')),
    isAll: flags.some(flag => /^--(all|mirror|branches)$/.test(flag)),
    isBare: refspecs.length === 0 || bare.some(spec => spec === 'HEAD' || spec === '@'),
  }
}

// main, and one name kept for trying these rules without touching main: the forge protects `guard-trial` the same way,
// so a refusal can be shown on it (the owner, 2026-11-28).
const PROTECTED = ['main', 'guard-trial']

function isMainRef(name: string): boolean {
  return PROTECTED.some(branch => name === branch || name === `refs/heads/${branch}`)
}

async function branchOf($: Engine, dir: string): Promise<string> {
  if (dir === '?') return ''
  const ran = await $.process.run(['git', '-C', dir, 'symbolic-ref', '--short', '-q', 'HEAD'], { timeoutMs: 5_000 }).catch(() => null)

  return ran === null ? '' : ran.stdout.trim()
}

// An HTTP call that writes to the forge, read one command at a time for the command-line tools (so a `| tr -d '\r'` after a GET is
// not curl's -d): curl with a method that is not GET or HEAD (a method held in a variable counts), or with a body and no -G; wget
// posting; HTTPie with a writing method or data items; and in Python or JavaScript code, a writing call however its method is
// spelled (requests.delete, request('DELETE'), fetch with method: 'POST', urlopen with data).
const CURL_METHOD = new RegExp(
  [String.raw`\s(?:-X|--request)[\s=]*['"]?(?!(?:GET|HEAD)\b)[A-Za-z$"{]`, String.raw`\s-[a-zA-Z]+X\s*['"]?(?!(?:GET|HEAD)\b)[A-Za-z$"{]`].join('|'),
)
const CURL_DATA = new RegExp(
  [
    String.raw`\s(?:-d|--data(?:-[a-z]+)?|-F|--form(?:-string)?|--json|-T|--upload-file)(?:[\s='"@]|$)`,
    String.raw`\s-[a-zA-Z]*[dFT](?:[\s='"@]|$)`,
    String.raw`\s-d\S`,
    String.raw`\$\{[^}]*:\+-(?:d|X|F)\b`,
  ].join('|'),
)
const CURL_GET = /\s(?:--get|-[a-zA-Z]*G[a-zA-Z]*)(?=\s|$)/
const WGET_WRITE = /--(?:post-data|post-file|body-data|body-file)\b|--method[=\s]+['"]?(?!(?:GET|HEAD)\b)[A-Za-z$]/i
const HTTPIE_WRITE = /^(?:\S*\/)?(?:http|https|xh|xhs)\b(?:\s+(?:-[a-zA-Z]\s+\S+|--\S+|-\S+))*\s+(?:post|put|patch|delete)\b|^(?:\S*\/)?(?:http|https|xh|xhs)\b.*\s[A-Za-z_][\w.[\]-]*(?::=|=)(?!=)/i
const CODE_WRITE = new RegExp(
  [
    String.raw`\.(?:post|put|patch|delete)\s*\(`,
    String.raw`\.request\s*\(\s*(?:method\s*=\s*)?['"](?:post|put|patch|delete)['"]`,
    String.raw`\bmethod\s*[:=]\s*['"](?:post|put|patch|delete)['"]`,
    String.raw`\b(?:urlopen|Request)\s*\([^)]*\bdata\s*=`,
    String.raw`\burlopen\s*\(\s*[^,()]+(?:\([^()]*\))?[^,()]*,\s*(?!timeout|context)[^)\s]`,
    String.raw`\bputrequest\s*\(\s*['"](?:post|put|patch|delete)['"]`,
  ].join('|'),
  'i',
)

// Whether a command, with the scripts it runs and the code it hands an interpreter, writes to the forge over HTTP. Nothing here does
// that by design: code reaches the forge by git alone, so a writing HTTP call can only be to its settings (branch protection, the
// repository, collaborators, keys, tokens, hooks), which are the owner's. The rule is wide in what it refuses: every kind of
// writing call (the owner, 2026-11-28). It reads text, so text that only mentions such a call can be refused too; that is accepted
// while real work never meets it, and one that does goes on the decisions page. Reading (a plain GET) is allowed. A line continued
// with a backslash is read as one line.
export function writesForge(text: string, forge: string): boolean {
  const flat = text.replace(/\\\r?\n/g, ' ')
  if (!flat.includes(forge)) return false
  for (const part of splitCommands(flat)) {
    if (!part.includes(forge)) continue
    if (/\bcurl\b/.test(part)) {
      if (CURL_METHOD.test(part)) return true
      if (!CURL_GET.test(part) && CURL_DATA.test(part)) return true
    }
    if (/\bwget\b/.test(part) && WGET_WRITE.test(part)) return true
    if (HTTPIE_WRITE.test(part.trim())) return true
  }

  return CODE_WRITE.test(flat)
}

// The heredocs a command feeds to an interpreter (`python3 - <<'PY'`): code that runs, where a heredoc written to a file is data.
export function fedToInterpreters(command: string): string[] {
  const found = command.matchAll(/\b(?:python3?|node|ruby|perl|deno|bun)\b[^\n<]*<<-?\s*(['"]?)(\w+)\1[^\n]*\n([\s\S]*?)\n\s*\2(?:\n|$)/g)

  return [...found].map(hit => hit[3] ?? '')
}

// What sessions write in the primary checkout by design: a handoff, and the questions of an unattended stretch.
export function isPrimaryPath(path: string, primary: string): boolean {
  if (path === '?' || worktreeOf(path, primary) !== primary) return false

  return !path.startsWith(`${primary}/.claude/handoffs/`) && path !== `${primary}/.claude/solo-questions.md`
}

// A git command that changes the primary checkout's files, its HEAD or its branch. The way it is kept current is let through:
// a fast-forward (`merge --ff-only`, `pull --ff-only`) and `checkout --detach origin/main`.
// The path a `git worktree add` is given, from what follows `worktree`: its first word that is no option and no option's value
// (`-b`, `-B` and `--reason` take one); '' when it has none, null when it is no `add`. Flags such as -q take no value, so
// `add -q -b next /abs/path` is /abs/path, not `next` (n1213c-idea-guard-worktree-q).
export function worktreeAddPath(rest: string): string | null {
  const words = rest.trim().split(/\s+/).filter(word => word !== '')
  if (words[0] !== 'add') return null
  for (let i = 1; i < words.length; i++) {
    const word = words[i]
    if (word === '--') return unquote(words[i + 1] ?? '')
    if (word === '-b' || word === '-B' || word === '--reason') {
      i++
      continue
    }
    if (word.startsWith('-')) continue
    return unquote(word)
  }
  return ''
}

export function changesPrimary(text: string): string | null {
  const git = gitParts(text)
  if (git === null) return null
  const { sub, rest } = git
  switch (sub) {
    case 'checkout':
      return /^(\s+-q)?\s+--detach(\s+-q)?\s+origin\/main\s*$/.test(rest) || /^\s+--help\s*$/.test(rest) ? null : sub
    case 'merge':
    case 'pull':
      return /\s--ff-only\b/.test(rest) ? null : sub
    case 'stash':
      return /^\s+(list|show)\b/.test(rest) ? null : sub
    case 'worktree': {
      const path = worktreeAddPath(rest)
      return path !== null && !path.startsWith('/') && !path.startsWith('../') && !path.startsWith('~') && !path.startsWith('$') ? 'worktree add (inside it)' : null
    }
    case 'switch':
    case 'reset':
    case 'restore':
    case 'rebase':
    case 'cherry-pick':
    case 'am':
    case 'apply':
    case 'revert':
    case 'clean':
    case 'commit':
      return /^\s+(--help|-h)\s*$/.test(rest) ? null : sub
    case 'bisect':
      return /^\s+(log|view|visualize|help|terms)\b/.test(rest) ? null : sub
    default:
      return null
  }
}

// The targets of a command's redirects that write: > FILE, >> FILE, &> FILE, >| FILE and >& FILE (but not >&2 or >&-), the target
// quoted or not; not a > inside quotes, a comparison [[ a > b ]], arithmetic (( i > 0 )) or a >( process substitution ).
function redirectTargets(text: string): string[] {
  const plain = text.replace(/\[\[[\s\S]*?\]\]/g, ' _ ').replace(/\(\([\s\S]*?\)\)/g, ' _ ')
  const out: string[] = []
  let quote: string | null = null
  for (let i = 0; i < plain.length; i += 1) {
    const c = plain[i] ?? ''
    if (quote !== null) {
      if (c === '\\' && quote === '"') i += 1
      else if (c === quote) quote = null
      continue
    }
    if (c === '\\') {
      i += 1
      continue
    }
    if (c === '$' && plain[i + 1] === "'") {
      let j = i + 2
      while (j < plain.length && plain[j] !== "'") j += plain[j] === '\\' ? 2 : 1
      i = j
      continue
    }
    if (c === "'" || c === '"') {
      quote = c
      continue
    }
    if (c !== '>') continue
    let j = i + 1
    if (plain[j] === '>' || plain[j] === '|') j += 1
    const toDescriptor = plain[j] === '&'
    if (toDescriptor) j += 1
    while (plain[j] === ' ' || plain[j] === '\t') j += 1
    if (plain[j] === '(') continue
    const word = tokens(plain.slice(j))[0] ?? ''
    const target = unquoteShell(word.split(/[;&|<>()]/)[0] ?? '')
    i = j + Math.max(0, word.length - 1)
    if (target === '' || (toDescriptor && /^(?:\d+|-)$/.test(target))) continue
    out.push(target)
  }

  return out
}

// The files an in-place sed or perl edits: the words after its script, which is the first plain word or the one -e or -f names.
function inPlaceFiles(text: string): string[] {
  const words = tokens(text).map(unquoteShell)
  const first = words[0] ?? ''
  if (first !== 'sed' && first !== 'perl') return []
  let inPlace = false
  let hasScript = false
  const files: string[] = []
  for (let k = 1; k < words.length; k += 1) {
    const word = words[k] ?? ''
    if (word === '--') continue
    if (first === 'sed' && /^--in-place/.test(word)) inPlace = true
    else if (/^-[a-zA-Z]*i/.test(word)) inPlace = true
    if (first === 'sed' ? /^(?:-[a-zA-Z]*[ef]|--expression|--file)$/.test(word) : /^-[a-zA-Z]*e$/.test(word)) {
      hasScript = true
      k += 1
      continue
    }
    if (word.startsWith('-') && word !== '-') continue
    if (!hasScript) {
      hasScript = true
      continue
    }
    files.push(word)
  }

  return inPlace ? files : []
}

// The files a simple command writes by a redirect, tee, or an in-place sed or perl, resolved from where it runs.
// A target behind a variable or a substitution is left out: the guard reads commands, it does not run them.
export function shellWrites(text: string, dir: string, home: string): string[] {
  const found = redirectTargets(text)
  // A quoted piece with a space or an angle bracket in it is data (a sed script, an echo's words), not a path.
  const bare = text.replace(/'[^']*'|"[^"]*"/g, piece => (/[\s<>]/.test(piece) ? ' _ ' : unquote(piece)))
  const tee = /(?:^|\|\s*)tee\s+(.*)$/.exec(bare)
  if (tee !== null) found.push(...(tee[1] ?? '').split(/\s+/).filter(word => word !== '' && !word.startsWith('-') && !/^\d*>/.test(word) && word !== '_SUB_'))
  found.push(...inPlaceFiles(text))

  return found
    .filter(path => path !== '' && path !== '_' && !path.includes('$') && !path.includes('_SUB_') && !path.startsWith('/dev/'))
    .map(path => resolvePath(path, dir, home))
    .filter(path => path !== '?')
}

function isInside(path: string, dir: string): boolean {
  return path === dir || path.startsWith(`${dir}/`)
}

function shorten(text: string, max = 80): string {
  const line = text.replace(/\s+/g, ' ').trim()

  return line.length > max ? `${line.slice(0, max - 1)}…` : line
}

function ago(ms: number): string {
  const minutes = Math.round(ms / MINUTE)
  if (minutes < 1) return 'just now'
  if (minutes < 60) return `${minutes}m ago`

  return `${Math.floor(minutes / 60)}h${String(minutes % 60).padStart(2, '0')}m ago`
}

// Heavy jobs running on the machine: a Gradle client, a game JVM it forked, or
// one of the project's heavy scripts as a process of its own. A shell whose
// command line merely mentions a script (a polling loop) does not count.
async function heavyProcs($: Engine): Promise<Proc[]> {
  const ran = await $.process.run(['pgrep', '-af', PROC_PATTERN], { timeoutMs: 5_000 })
  const procs: Proc[] = []
  for (const line of ran.stdout.split('\n')) {
    const found = /^(\d+)\s+(.*)$/.exec(line.trim())
    if (found === null) continue
    const command = found[2] ?? ''
    const argv = command.split(/\s+/)
    const exe = (argv[0] ?? '').split('/').pop() ?? ''
    const isJava = exe.startsWith('java') && /GradleWrapperMain|devlaunch|BootstrapLauncher/.test(command)
    const isScript = SCRIPT_ARG.test(argv[0] ?? '') || (/^(bash|sh|zsh)$/.test(exe) && SCRIPT_ARG.test(argv[1] ?? ''))
    if (!isJava && !isScript) continue
    const cwd = await $.process
      .run(['readlink', `/proc/${found[1]}/cwd`], { timeoutMs: 5_000 })
      .then(
        r => r.stdout.trim() || '?',
        () => '?',
      )
    procs.push({ pid: Number(found[1]), command, cwd })
    if (procs.length >= 8) break
  }

  return procs
}

async function isLockHeld($: Engine, lock: string): Promise<boolean> {
  const ran = await $.process.run(['flock', '-n', lock, 'true'], { timeoutMs: 5_000 }).catch(() => null)

  return ran !== null && ran.exitCode === 1
}

function describe(procs: readonly Proc[]): string {
  return procs
    .slice(0, 3)
    .map(p => `pid ${p.pid} \`${shorten(p.command.replace(/^\S*java\s.*?(GradleWrapperMain|devlaunch\S*|BootstrapLauncher)/, '$1'), 60)}\` in ${p.cwd}`)
    .join('; ')
}

function hasBracketTrick(pattern: string): boolean {
  return /\[[^\]]+\]/.test(pattern)
}

async function envOf($: Engine): Promise<Env> {
  const env: Record<string, string> = {}
  const home = await $.env.get('HOME').catch(() => undefined)
  const jobDir = await $.env.get('CLAUDE_JOB_DIR').catch(() => undefined)
  if (typeof home === 'string' && home !== '') env.HOME = home
  if (typeof jobDir === 'string' && jobDir !== '') env.CLAUDE_JOB_DIR = jobDir

  return env
}

// Scripts an earlier call wrote and this one runs are read and checked as well: a shell script (bash x.sh, source x.sh, ./x.sh,
// /tmp/x.sh, bash < x.sh) for its commands, and a Python or JavaScript file (python3 x.py, node x.mjs) for the commands it runs;
// both for the forge rule's text. Four at most; the project's own tools/ scripts are judged by name.
async function runFiles($: Engine, command: string, found: readonly Segment[], env: Env): Promise<{ segments: Segment[]; texts: string[] }> {
  const all = [...found]
  const texts: string[] = []
  const home = env.HOME ?? ''
  let reads = 0
  for (const seg of found) {
    const shell = shellInvocation(seg.text)
    const first = unquoteShell(tokens(seg.text)[0] ?? '')
    const direct = /\//.test(first) && /\.(?:sh|bash)$|^[^.]*$/.test(first.split('/').pop() ?? '') ? first : null
    const asShell = shell?.mode === 'file' ? (shell.file ?? null) : direct
    const asCode = interpreterFile(seg.text)
    const path = asShell ?? asCode
    if (path === null || path.includes('$') || reads >= 4) continue
    const full = resolvePath(path, seg.dir, home)
    // A script this same command writes is read from the command, not the old copy on disk.
    const isWrittenHere = new RegExp(`>\\s*["']?[^\\s"']*${escape(path.split('/').pop() ?? path)}["']?`).test(command)
    if (full === '?' || /\/tools\//.test(full) || isWrittenHere) continue
    reads += 1
    const text = await $.fs.read(full).catch(() => null)
    if (typeof text !== 'string' || text.length > MAX_SCRIPT_BYTES) continue
    texts.push(text)
    if (asShell !== null) all.push(...segments(text, seg.dir, env))
    else for (const run of shellStringsIn(text)) all.push(...segments(run, seg.dir, env))
  }

  return { segments: all, texts }
}

// Whether a path is a project worktree's own PROGRESS.md.
export function isProgressFile(path: string, primary: string): boolean {
  const tree = worktreeOf(path, primary)

  return tree !== null && path === `${tree}/PROGRESS.md`
}

// Whether a shell command writes a worktree's PROGRESS.md.
export function writesProgress(command: string, found: readonly Segment[], primary: string, isHere: boolean): boolean {
  const inProject = (dir: string) => isHere || worktreeOf(dir, primary) !== null

  return found.some(seg => inProject(seg.dir) && PROGRESS_SHELL_WRITE.test(seg.text)) || ((isHere || found.some(seg => inProject(seg.dir))) && interpreterCode(command).some(pythonWritesProgress))
}

// Whether Python code writes a file named PROGRESS.md: (root / "PROGRESS.md").write_text(...), open('PROGRESS.md', 'w'),
// Path('PROGRESS.md').open('a'), or a NAME whose last binding before the write is such a path (p = 'PROGRESS.md' ... open(p, 'w'),
// p.write_text(s)). Text the code only holds, a comment or a quoted replacement, writes nothing.
export function pythonWritesProgress(code: string): boolean {
  const text = codeOutsideStrings(code)
  if (PROGRESS_PY_WRITE.test(text)) return true
  const bindings = [...text.matchAll(PROGRESS_PATH_BINDING)].map(found => ({ at: found.index ?? 0, name: found[1] ?? '', isProgress: PROGRESS_PATH_VALUE.test((found[2] ?? '').trim()) }))
  const writes = /\b([A-Za-z_]\w*)\.(?:write_text|write_bytes)\(|\b([A-Za-z_]\w*)\.open\(\s*(?:mode\s*=\s*)?['"][rbt]*[wax+]|\bopen\(\s*([A-Za-z_]\w*)\s*,\s*(?:mode\s*=\s*)?['"][rbt]*[wax+]/g
  for (const write of text.matchAll(writes)) {
    const name = write[1] ?? write[2] ?? write[3] ?? ''
    const last = bindings.filter(binding => binding.name === name && binding.at < (write.index ?? 0)).pop()
    if (last?.isProgress === true) return true
  }

  return false
}

async function shellWritesProgress($: Engine, command: string, settings: Settings): Promise<boolean> {
  const start = await $.session.cwd()
  const isHere = worktreeOf(await $.session.root(), settings.primary) !== null || worktreeOf(start, settings.primary) !== null

  return writesProgress(command, segments(command, start, await envOf($)), settings.primary, isHere)
}

// The tool's result with the warnings after it, which the model reads and the person does not see.
// A refused or failed call wrote and read nothing, so it goes back as it came.
function warned<R extends ToolCallResult>(result: R, notes: readonly string[] = [PROGRESS_NOTE]): R {
  if (result.deny !== undefined || result.isError === true || notes.length === 0) return result

  return { ...result, context: [...(result.context ?? []), ...notes] }
}

// The files tools/fault.py has broken on purpose in worktree `tree`, as absolute paths: none when it has no fault in.
async function faultedIn($: Engine, tree: string): Promise<string[]> {
  const text = await $.fs.read(`${tree}/${FAULT_BACKUP}`).catch(() => null)
  if (typeof text !== 'string' || text.trim() === '') return []
  let entries: unknown
  try {
    entries = JSON.parse(text)
  } catch {
    return []
  }
  if (!Array.isArray(entries)) return []

  return entries.flatMap((entry: unknown) => {
    const path = typeof entry === 'object' && entry !== null ? (entry as { path?: unknown }).path : undefined

    return typeof path === 'string' && path !== '' ? [path.startsWith('/') ? path : `${tree}/${path}`] : []
  })
}

// What Claude is told after reading a file tools/fault.py has broken on purpose (the owner's "Build it" on n1129o-guard-fault-read-warning).
export function faultNote(read: readonly string[]): string {
  const files = read.join(', ')
  const verb = read.length === 1 ? 'is' : 'are'

  return (
    `reclaimer-guard: ${files} ${verb} broken on purpose right now: tools/fault.py has a fault in for a check (the worktree's ${FAULT_BACKUP} names it). ` +
    'What was just read there is the fault, not the code. Read it again once the check has put it back (tools/fault.py --restore in that worktree, if no run is going); tools/stretch-status.sh says which worktrees have one in.'
  )
}

// Of `paths`, absolute, the ones tools/fault.py has broken on purpose, looked up in the worktrees they are in (a few at most).
export async function faultedOf($: Engine, paths: readonly string[], primary: string): Promise<string[]> {
  const trees = new Map<string, string[]>()
  for (const path of paths) {
    const tree = worktreeOf(path, primary)
    if (tree === null || path === tree) continue
    if (!trees.has(tree) && trees.size >= MOST_FAULT_TREES) continue
    trees.set(tree, [...(trees.get(tree) ?? []), path])
  }
  const found: string[] = []
  for (const [tree, wanted] of trees) {
    const broken = new Set(await faultedIn($, tree))
    if (broken.size === 0) continue
    for (const path of wanted) if (broken.has(path) && !found.includes(path)) found.push(path)
  }

  return found
}

// The files a shell command names, resolved where each part of it runs: every word that is not a flag and has no expansion left in it.
async function shellPaths($: Engine, command: string): Promise<string[]> {
  const env = await envOf($)
  const home = env.HOME ?? ''
  const out: string[] = []
  for (const seg of segments(command, await $.session.cwd(), env)) {
    for (const word of tokens(seg.text).slice(1).map(unquoteShell)) {
      if (word === '' || word.startsWith('-') || word.includes('$')) continue
      const full = resolvePath(word, seg.dir, home)
      if (full !== '?' && !out.includes(full)) out.push(full)
    }
  }

  return out
}

// Whether a path is the debug list of the project: docs/debug-commands.md in the primary checkout or one of its worktrees. A file of
// that name anywhere else (another project, the scratchpad) is not.
export function isDebugList(path: string, primary: string): boolean {
  const tree = worktreeOf(path, primary)

  return tree !== null && path === `${tree}/${DEBUG_LIST}`
}

// Whether a Read takes the debug list whole: no limit, or one over MOST_DEBUG_LINES lines.
export function readsDebugListWhole(path: string, limit: unknown, primary: string): boolean {
  return isDebugList(path, primary) && (typeof limit !== 'number' || !(limit > 0 && limit <= MOST_DEBUG_LINES))
}

// A command that prints a file, or the text it reads, whole or in part. `files`: the files it reads ('-' for its input); `blobs`: the
// paths of git objects it prints (REV:path, relative to the tree's top, or to the folder when they start with ./ or ../); `isWide`:
// it prints more than the debug list's limit; `isRedirected`: its output goes to a file instead.
type Printer = { files: string[]; blobs: string[]; isWide: boolean; isRedirected: boolean }

// Whether a head or tail prints more of a file than the debug list's limit, read from its words, and the files it names. A count
// that runs to the end (tail -n +N, head -n -N) or carries a unit (-c 1M) is wide; none given is 10 lines; the last one given wins,
// as in coreutils.
function headOf(name: string, words: readonly string[]): { isWide: boolean; files: string[] } {
  let isBytes = false
  let count = 10
  const files: string[] = []
  const valueOf = (raw: string): number => {
    const found = /^([+-]?)(\d+)$/.exec(raw)
    if (found === null) return Infinity
    if ((found[1] === '+' && name === 'tail') || (found[1] === '-' && name === 'head')) return Infinity

    return Number(found[2])
  }
  for (let i = 1; i < words.length; i += 1) {
    const word = words[i] ?? ''
    const option = /^(?:-([nc])(.*)|--(lines|bytes)(?:=(.*))?)$/.exec(word)
    if (option !== null) {
      isBytes = option[1] === 'c' || option[3] === 'bytes'
      let raw = option[2] ?? option[4] ?? ''
      if (raw === '' && option[4] === undefined) {
        raw = words[i + 1] ?? ''
        i += 1
      }
      count = valueOf(raw)
      continue
    }
    const old = /^-(\d+)$/.exec(word)
    if (old !== null) {
      isBytes = false
      count = Number(old[1])
      continue
    }
    if (word.startsWith('-') && word !== '-') continue
    files.push(word)
  }

  return { isWide: count > (isBytes ? MOST_DEBUG_BYTES : MOST_DEBUG_LINES), files }
}

// Whether a sed script prints more lines than the debug list's limit. With -n only a p command prints: one with no address, or a
// range A,$ or A,B or A,+N over the limit, is wide; a regular expression's lines or range is a filter. Without -n every line is
// printed unless a q at line 120 or before ends it.
function sedIsWide(commands: readonly string[], isQuiet: boolean): boolean {
  const each = commands.flatMap(script => script.split(/[;\n]/)).map(command => command.trim()).filter(command => command !== '')
  if (!isQuiet) return !each.some(command => /^\d+q$/.test(command) && Number(command.slice(0, -1)) <= MOST_DEBUG_LINES)

  return each.some(command => {
    const print = /^(?:(\d+|\$)(?:\s*,\s*(\+?\d+|\$))?)?\s*p$/.exec(command)
    if (print === null) return false
    const [, from, to] = print
    if (from === undefined) return true
    if (to === undefined || from === '$') return false
    if (to === '$') return true
    const count = to.startsWith('+') ? Number(to.slice(1)) + 1 : Number(to) - Number(from) + 1

    return count > MOST_DEBUG_LINES
  })
}

// sed's script, files and -n, or null for sed -i (it writes the file, printing nothing) and sed -f (a script file it cannot see).
function sedOf(words: readonly string[]): { isWide: boolean; files: string[] } | null {
  const scripts: string[] = []
  const rest: string[] = []
  let isQuiet = false
  for (let i = 1; i < words.length; i += 1) {
    const word = words[i] ?? ''
    if (word === '--') {
      rest.push(...words.slice(i + 1))
      break
    }
    if (/^(?:-[a-zA-Z]*[if]|--in-place|--file)/.test(word)) return null
    const expression = /^(?:-([a-zA-Z]*)e(.*)|--expression(?:=(.*))?)$/.exec(word)
    if (expression !== null) {
      if ((expression[1] ?? '').includes('n')) isQuiet = true
      const raw = expression[2] ?? expression[3] ?? ''
      if (raw === '') {
        scripts.push(words[i + 1] ?? '')
        i += 1
      } else {
        scripts.push(raw)
      }
      continue
    }
    if (/^(?:--quiet|--silent)$/.test(word) || /^-[a-zA-Z]*n[a-zA-Z]*$/.test(word)) {
      isQuiet = true
      continue
    }
    if (/^-l$|^--line-length$/.test(word)) {
      i += 1
      continue
    }
    if (word.startsWith('-') && word !== '-') continue
    rest.push(word)
  }
  if (scripts.length === 0) scripts.push(rest.shift() ?? '')

  return { isWide: sedIsWide(scripts, isQuiet), files: rest }
}

// awk's program and files: a program that prints every line as it is (1, {print}, {print $0}) is wide; any other is a filter. null
// for awk -f (a program file it cannot see).
function awkOf(words: readonly string[]): { isWide: boolean; files: string[] } {
  const rest: string[] = []
  for (let i = 1; i < words.length; i += 1) {
    const word = words[i] ?? ''
    if (/^-[Fv]$/.test(word)) {
      i += 1
      continue
    }
    if (/^-f/.test(word)) return { isWide: false, files: [] }
    if (word.startsWith('-') && word !== '-') continue
    rest.push(word)
  }
  const program = (rest.shift() ?? '').trim()

  return { isWide: /^(?:1|\{\s*print(?:\s+\$0)?\s*;?\s*\})$/.test(program), files: rest }
}

// The objects git show or git cat-file prints whole: their REV:path words. A word of another form is a commit, a diff or a search.
function gitBlobsOf(words: readonly string[]): string[] | null {
  let i = 1
  while (i < words.length) {
    const word = words[i] ?? ''
    if (/^-[Cc]$|^--(?:git-dir|work-tree|namespace)$/.test(word)) i += 2
    else if (word.startsWith('-')) i += 1
    else break
  }
  const sub = words[i] ?? ''
  if (sub !== 'show' && sub !== 'cat-file') return null

  return words
    .slice(i + 1)
    .map(word => /^[^:\s-][^:\s]*:(?!\/)(\S+)$|^:(?:[0-3]:)?(?!\/)(\S+)$/.exec(word))
    .flatMap(found => (found === null ? [] : [found[1] ?? found[2] ?? '']))
}

// A command that prints files, or a head, tail, sed or awk of them, or text it reads (tee, sort, uniq), or a git object: the files
// it reads (an input redirect's too), whether it prints more than the debug list's limit, and whether its output goes to a file
// instead. null for any other command.
export function printerOf(text: string): Printer | null {
  const all = tokens(text).map(unquoteShell)
  const name = (all[0] ?? '').replace(/^.*\//, '')
  if (!['cat', 'less', 'more', 'nl', 'tac', 'bat', 'batcat', 'head', 'tail', 'sed', 'awk', 'gawk', 'mawk', 'tee', 'sort', 'uniq', 'git'].includes(name)) return null
  // Redirects first: an output one to a file means nothing is printed, an input one names a file.
  const words: string[] = [name]
  const files: string[] = []
  let isRedirected = false
  for (let i = 1; i < all.length; i += 1) {
    const word = all[i] ?? ''
    const redirect = /^(\d*|&)(>>?|<)(&?)(.*)$/.exec(word)
    if (redirect === null || word === '-') {
      words.push(word)
      continue
    }
    const [, fd, op, amp, rest] = redirect
    let target = rest ?? ''
    if (target === '') {
      target = all[i + 1] ?? ''
      i += 1
    }
    if (op === '<') {
      if (amp === '' && (fd === '' || fd === '0')) files.push(target)
    } else if ((fd === '' || fd === '1' || fd === '&') && amp === '' && !['/dev/stdout', '/dev/tty', '/dev/fd/1'].includes(target)) {
      isRedirected = true
    }
  }
  const named = (more: { isWide: boolean; files: string[] } | null): Printer | null =>
    more === null ? null : { files: [...files, ...more.files], blobs: [], isWide: more.isWide, isRedirected }
  const plain = words.slice(1).filter(word => word === '-' || !word.startsWith('-'))
  switch (name) {
    case 'head':
    case 'tail':
      return named(headOf(name, words))
    case 'sed':
      return named(sedOf(words))
    case 'awk':
    case 'gawk':
    case 'mawk':
      return named(awkOf(words))
    case 'git': {
      const blobs = gitBlobsOf(words)

      return blobs === null ? null : { files: [], blobs, isWide: true, isRedirected }
    }
    // tee prints what it reads as well as writing its files.
    case 'tee':
      return { files: files.length > 0 ? files : ['-'], blobs: [], isWide: true, isRedirected }
    case 'sort': {
      const read: string[] = []
      let isOut = isRedirected
      for (let i = 1; i < words.length; i += 1) {
        const word = words[i] ?? ''
        if (/^-[ktSTo]$|^--(?:key|field-separator|buffer-size|temporary-directory|output)$/.test(word)) {
          if (/o$|output$/.test(word) && !['/dev/stdout', '-'].includes(words[i + 1] ?? '')) isOut = true
          i += 1
          continue
        }
        if (/^-o.|^--output=/.test(word)) isOut = true
        if (word.startsWith('-') && word !== '-') continue
        read.push(word)
      }

      return { files: [...files, ...read], blobs: [], isWide: true, isRedirected: isOut }
    }
    // uniq IN OUT writes OUT.
    case 'uniq':
      return { files: [...files, ...plain.slice(0, 1)], blobs: [], isWide: true, isRedirected: isRedirected || plain.length > 1 }
    // bat -r A:B prints only those lines.
    case 'bat':
    case 'batcat': {
      const range = words.findIndex(word => /^(?:-r|--line-range)(?:=|$)/.test(word))
      const spec = range === -1 ? null : (/=(.*)$/.exec(words[range] ?? '')?.[1] ?? words[range + 1] ?? '')
      const bounds = spec === null ? null : /^(\d+):(\d+)$/.exec(spec)
      const isWide = spec === null || (bounds !== null && Number(bounds[2]) - Number(bounds[1]) + 1 > MOST_DEBUG_LINES) || /^\d*:$/.test(spec)

      return { files: [...files, ...plain.filter(word => word !== spec)], blobs: [], isWide, isRedirected }
    }
    default:
      return { files: [...files, ...plain], blobs: [], isWide: true, isRedirected }
  }
}

// The project's debug list a simple command prints whole to Claude, or null: a printer of it over the limit, with its output not
// sent to a file and piped through nothing but more of the same (cat, less, tee, sort, a wide head, tail or sed ...). A filter in
// the pipe (grep, wc, a narrow head, the lookup, a <(...) the command around it reads) lets it through, as do grep and sed -n with
// a range on the file itself.
export function printsDebugListWhole(seg: Segment, primary: string, home: string): string | null {
  const printer = printerOf(seg.text)
  if (printer === null || !printer.isWide || printer.isRedirected) return null
  const tree = worktreeOf(seg.dir, primary)
  const paths = [
    ...printer.files.filter(file => file !== '-').map(file => resolvePath(file, seg.dir, home)),
    ...printer.blobs.map(blob => (/^\.\.?\//.test(blob) ? resolvePath(blob, seg.dir, home) : tree === null ? '?' : resolvePath(blob, tree, home))),
  ]
  const list = paths.find(path => isDebugList(path, primary))
  if (list === undefined) return null
  const isPrinted = (seg.into ?? []).every(stage => {
    const next = printerOf(stage)

    return next !== null && next.isWide && !next.isRedirected && next.blobs.length === 0 && next.files.every(file => file === '-')
  })

  return isPrinted ? list : null
}

export async function judge($: Engine, command: string, settings: Settings): Promise<Verdict | null> {
  const env = await envOf($)
  const start = await $.session.cwd()
  const root = await $.session.root()
  const isRootInProject = worktreeOf(root, settings.primary) !== null
  let procs: Proc[] | null = null
  // A test client a `quick.sh stop` earlier in this command stops (it waits for
  // the exit, killing after 20 s) is gone by the later parts (owner, 2026-11-16).
  const stopped: string[] = []
  const isStoppedClient = (p: Proc) => /devlaunch/.test(p.command) && stopped.some(tree => p.cwd !== '?' && isInside(p.cwd, tree))
  const running = async () => (procs ??= await heavyProcs($).catch(() => [])).filter(p => !isStoppedClient(p))

  for (const seg of (await runFiles($, command, segments(command, start, env), env)).segments) {
    // The project's file, wherever the command runs.
    const list = printsDebugListWhole(seg, settings.primary, env.HOME ?? '')
    if (list !== null) return { rule: 'debug list whole', reason: await debugListNote($, list) }
    const tree = worktreeOf(seg.dir, settings.primary)
    if (tree === null && !isRootInProject) continue
    const text = seg.text
    const heavy = heavyOf(text)

    if (callsGitHub(text)) {
      return {
        rule: 'github',
        reason: 'GitHub is only a mirror the forge pushes to (since 2026-12-09), so nothing may call GitHub but the reads `gh run list|view|watch|download`, `gh workflow list|view`, `gh api` with GET and `gh auth status`, and the one write `gh workflow run build.yml` on main with at most `-f seed=N` (docs/machine.md). The code lives on the forge: the `origin` remote.',
      }
    }

    const push = pushOf(text)
    if (push !== null && (push.isAll || push.targets.some(isMainRef) || (push.isBare && PROTECTED.includes(await branchOf($, seg.dir))))) {
      return push.isForce
        ? {
            rule: 'force push to main',
            reason: 'a forced push rewrites main for every checkout and both machines, and nothing here ever needs one. main moves only through `tools/land.sh` (or `tools/ship.sh`), which pushes without force.',
          }
        : {
            rule: 'push to main',
            reason:
              'main moves only through `tools/land.sh BRANCH` (or `tools/ship.sh`), which refuses a branch that has not passed `tools/verify.sh` here (CLAUDE.md, rule 8). A push straight to main, a delete of it, or a push of every branch skips that check. Push the branch under its own name and land it.',
          }
    }

    if (/^pkill\b/.test(text) && /\s(?:-[a-zA-Z]*f|--full\b)/.test(text) && !hasBracketTrick(text)) {
      return {
        rule: 'pkill -f',
        reason:
          'a `pkill -f` pattern also matches the shell running this command, so it kills that shell (docs/machine.md). Find the PID first (`pgrep -af PATTERN`) and kill that PID, or write the pattern as `[g]ameTest` so it cannot match itself.',
      }
    }

    if (tree !== null && /(^|[\s/])tools\/client-test\/quick\.sh\s+stop\b/.test(text)) stopped.push(tree)

    // tools/ci-local.sh builds in its own clean checkout (<primary>-ci), wherever it starts (owner, 2026-11-16).
    const isCiLocal = /(^|[\s/])tools\/ci-local\.sh\b/.test(text)
    if (tree !== null && tree === settings.primary && heavy.isHeavy && !isCiLocal) {
      return {
        rule: 'primary checkout',
        reason: `${settings.primary} is the primary checkout: Claude Code starts there and reads its CLAUDE.md, so it stays on a current main and nothing builds there (docs/machine.md). Build and test in ${settings.primary}-main.`,
      }
    }

    if (heavy.isWrapped && heavy.isSelfLocking) {
      return {
        rule: 'showcase in heavy.sh',
        reason: 'tools/showcase.sh takes the heavy-job lock itself, so inside tools/heavy.sh it waits on its own lock forever. Run it on its own.',
      }
    }

    if (heavy.isHeavy && !heavy.isSelfLocking && !heavy.isLight) {
      // tools/heavy.sh may run a second job in its slot 2, "<lock>.2" (heavy-two-slots): either lock held means heavy.sh's jobs run.
      const isHeld = (await isLockHeld($, settings.lock)) || (await isLockHeld($, `${settings.lock}.2`))
      // A ship's precheck, the fastTest it runs and the tool tests are light jobs beside a heavy one: no clash (n1209m-guard-precheck).
      const all = []
      for (const p of await running()) if (!(await isLightJob($, p.pid))) all.push(p)
      // Unwrapped: anything heavy on the machine is a clash. Wrapped: heavy.sh
      // waits for the lock and for the Android build, but not for one of this
      // project's heavy jobs someone started without the lock.
      const others = heavy.isWrapped ? all.filter(p => worktreeOf(p.cwd, settings.primary) !== null) : all
      const isClash = heavy.isWrapped ? !isHeld && others.length > 0 : isHeld || others.length > 0
      if (isClash) {
        const what = others.length > 0 ? describe(others) : `the lock ${settings.lock} is held`
        return {
          rule: 'one heavy job',
          reason: heavy.isWrapped
            ? `a heavy job is running outside tools/heavy.sh (${what}), so the lock is free and heavy.sh would not wait for it. Two at once ran this machine out of memory on 2026-11-02 (docs/machine.md). Wait for that job to end first.`
            : `another heavy job is running (${what}). Two at once ran this machine out of memory on 2026-11-02 (docs/machine.md). Run it as \`tools/heavy.sh ${shorten(heavy.inner, 60)}\`, in the background, so it waits for the lock.`,
        }
      }
    }

    if (tree !== null && tree === settings.primary) {
      const change = changesPrimary(text)
      if (change !== null) {
        return {
          rule: 'primary checkout: git',
          reason: `${settings.primary} is the primary checkout: it stays on a current main and nothing is changed there (docs/machine.md). A git ${change} there moves it off main or changes its files. Do it in a worktree (${settings.primary}-wN); only a fast-forward to origin/main keeps the primary current.`,
        }
      }
    }
    const written = shellWrites(text, seg.dir, env.HOME ?? '').find(path => isPrimaryPath(path, settings.primary))
    if (written !== undefined) {
      return {
        rule: 'primary checkout: write',
        reason: `${written} is in the primary checkout, where nothing is edited (docs/machine.md): it stays a clean copy of main. Write it in a worktree (${settings.primary}-wN), or in the scratchpad if it is a log or a temporary file.`,
      }
    }

    const verb = tree === null ? null : touchesWorkTree(text)
    if (tree !== null && verb !== null) {
      const there = (await running()).filter(p => p.cwd !== '?' && isInside(p.cwd, tree))
      if (there.length > 0) {
        return {
          rule: 'git under a build',
          reason: `a build is running in ${tree} (${describe(there)}). A git ${verb} there now changes the files under it and corrupts that run (docs/machine.md). Wait for it to finish, or do this in another worktree such as ${settings.primary}-ci.`,
        }
      }
    }
  }

  const runnable = runnableText(command)
  if (isRootInProject || worktreeOf(start, settings.primary) !== null) {
    const codes = interpreterCode(command)
    const all = [runnable, ...fedToInterpreters(command), ...codes, ...codes.flatMap(shellStringsIn), ...(await runFiles($, command, segments(command, start, env), env)).texts].join('\n')
    if (writesForge(all, settings.forge)) {
      return {
        rule: 'forge settings',
        reason: `this writes to the forge (${settings.forge}) over HTTP. Code reaches the forge by git alone, so such a call can only change its settings: branch protection, the repository's settings, collaborators, SSH keys, tokens or hooks. Those are the owner's to change, by hand (the owner, 2026-11-28). Reading them (a plain GET) is allowed; if a setting should change, say which and why, and the owner changes it.`,
      }
    }
  }

  // Killing what a `pgrep -f` finds also kills the shell that runs this command, whose own command line holds the pattern. Refused
  // when the PIDs of a pgrep -f (or --full) whose pattern has no bracket reach a kill: kill $(pgrep ...) or with backticks, a NAME or
  // loop variable set from pgrep and then killed, pgrep piped (through filters) into xargs kill or a while-read loop that kills, and
  // Python's os.kill over a pgrep it runs. A kill of plain numbers, or a pgrep that only lists, is not.
  const code = interpreterCode(command)
  const killText = [runnable, ...code.flatMap(shellStringsIn)].join('\n')
  const PGREP_F = String.raw`pgrep((?:\s+-\S+)*?\s+(?:-[a-zA-Z]*f[a-zA-Z]*|--full)(?:\s+-\S+)*)\s+(\S+)`
  const PGREP_F_PATTERN = String.raw`pgrep(?:\s+-\S+)*?\s+(?:-[a-zA-Z]*f[a-zA-Z]*|--full)(?:\s+-\S+)*\s+(\S+)`
  const unbracketed = (found: RegExpMatchArray | null) => found !== null && !hasBracketTrick(found[2] ?? '')
  const fed: boolean[] = []
  for (const found of killText.matchAll(new RegExp(String.raw`\bkill\b[^;&|\n]*(?:\$\(|\x60)\s*${PGREP_F}`, 'g'))) fed.push(unbracketed(found))
  for (const found of killText.matchAll(new RegExp(String.raw`\b${PGREP_F}[^;&\n]*\|(?:[^;&\n|]*\|)*\s*(?:xargs\b[^;&|\n]*\bkill\b|while\b[\s\S]*?\bkill\b)`, 'g'))) fed.push(unbracketed(found))
  for (const found of killText.matchAll(new RegExp(String.raw`(?:\b([A-Za-z_]\w*)=|\bfor\s+([A-Za-z_]\w*)\s+in\s+)["']?(?:\$\(|\x60)\s*${PGREP_F_PATTERN}`, 'g'))) {
    const name = found[1] ?? found[2] ?? ''
    const pattern = found[3] ?? ''
    if (name !== '' && !hasBracketTrick(pattern) && new RegExp(String.raw`\bkill\b[^;&|\n]*\$\{?${name}\b`).test(killText)) fed.push(true)
  }
  const pythonKill = /\.kill\s*\(/.test(code.join('\n')) && new RegExp(String.raw`\b${PGREP_F}`).test(code.flatMap(shellStringsIn).join('\n'))
  const pgreps = fed.filter(Boolean)
  const kills = pgreps.length > 0 || pythonKill
  if (kills && (isRootInProject || worktreeOf(start, settings.primary) !== null)) {
    return {
      rule: 'kill by pgrep -f',
      reason:
        'a `pgrep -f` pattern also matches the shell running this command, so this kills that shell (docs/machine.md). Run `pgrep -af PATTERN` first and kill the PIDs it prints, or write the pattern as `[g]ameTest` so it cannot match itself.',
    }
  }

  return null
}

async function pausedUntil($: Engine): Promise<number> {
  const value = await $.store.get(PAUSE_KEY)

  return typeof value === 'number' ? value : 0
}

async function status($: Engine): Promise<string> {
  const now = await $.clock.now()
  const until = await pausedUntil($)
  const state = until > now ? `paused for ${Math.ceil((until - now) / MINUTE)} more min` : 'on'
  const last = refusals[refusals.length - 1]
  const log =
    last === undefined
      ? 'Nothing refused since it last loaded.'
      : `Refused since it last loaded: ${refusals.length}; the last ${ago(now - last.at)}, ${last.rule}: \`${last.command}\`.`

  return [
    `reclaimer-guard is ${state}. In Void Reclaimer's folders it refuses:`,
    '- git checkout, switch, stash, rebase, reset --hard, merge, pull, restore or clean in a worktree while a Gradle run or test script runs there',
    '- a heavy job (gradlew, verify, ci-local, gametest, land, ship, client start) outside tools/heavy.sh while another heavy job runs, and one inside it while a heavy job runs outside the lock; a syntax check (`bash -n FILE`), `tools/ship.sh --precheck` and its fastTest, and `tools/verify.sh tools` are light, and pass',
    '- tools/showcase.sh inside tools/heavy.sh, where it waits on its own lock',
    '- a build in the primary checkout',
    '- an Edit or Write of a file in the primary checkout, a shell redirect, tee or sed -i into it, and a git command that changes it (checkout, switch, reset, commit, stash, rebase, a worktree added inside it, ...); a handoff, solo-questions.md and a fast-forward to origin/main pass',
    '- a push to main, a delete of it, or a push of every branch: main moves only through tools/land.sh or tools/ship.sh; a forced one is named as such',
    '- an HTTP call that writes to the forge (curl, wget, HTTPie or Python with POST, PUT, PATCH or DELETE, or a body): branch protection, repository settings, collaborators, SSH keys, tokens and hooks are the owner\'s to change; reading them is allowed',
    '- the same for the branch guard-trial, which exists to try these rules on: the forge protects it as it does main (no forced push, no delete)',
    '- `pkill -f` or `kill $(pgrep -f …)`, whose pattern also matches the shell running it',
    '- anything that calls GitHub but a read through gh (`gh run list|view|watch|download`, `gh workflow list|view`, `gh api` with GET, `gh auth status`; the one write: `gh workflow run build.yml` on main, at most `-f seed=N`): GitHub is a mirror the forge pushes to, its Actions the CI',
    `- reading ${DEBUG_LIST} whole (a Read with no limit or one over ${MOST_DEBUG_LINES} lines; cat, less, more, nl, tac, a git show of it, or a head, tail or sed -n range over ${MOST_DEBUG_LINES} lines, with no filter after it in a pipe): find the tool with tools/debug_lookup.py and read the rows it names`,
    'It also warns, without refusing, when PROGRESS.md is written outside tools/progress_fold.py (an Edit, a Write, or a shell sed -i, redirect, tee or Python write): the warning reaches Claude after the write.',
    'It warns too, after the read, when a file tools/fault.py has broken on purpose for a check is read (a Read, or a shell command naming it): what was read is the fault, not the code.',
    'Every ten minutes it also asks tools/ci_due.py whether the full CI is due, and tells the session once when a run becomes due and once when it becomes overdue.',
    'It reads commands, not a shell: a command it cannot make sense of, or a check that fails, is let through.',
    log,
    '/guard off [minutes] pauses it (60 by default); /guard on turns it back on.',
  ].join('\n')
}

// What a session is told when the full CI's line (tools/ci_due.py --status) says a run is due or overdue; null for any other line.
export function ciNotice(line: string): { kind: 'due' | 'overdue'; text: string } | null {
  if (line.startsWith('Full CI: overdue')) return { kind: 'overdue', text: `reclaimer-guard, the full CI's timer: ${line}` }
  if (line.startsWith('Full CI: due now')) {
    return {
      kind: 'due',
      text: `reclaimer-guard, the full CI's timer: ${line} The full CI runs on the GitHub mirror: read main's last run (python3 tools/ci_gh.py); green on a commit holding the due merges, record it (python3 tools/ci_gh.py --record) and ship that as its own PR; red, a follow-up PR first; none yet, wait for it or start one (python3 tools/ci_gh.py --start). This is said once.`,
    }
  }

  return null
}

// Every ten minutes, in a Void Reclaimer session: fetch main, ask whether the full CI is due, and tell the session once when it
// becomes due and once when it becomes overdue (the owner, 2026-11-28: a run made due by the clock alone had nothing to say so).
async function ciTick($: Engine, settings: Settings): Promise<void> {
  if ((await pausedUntil($)) > (await $.clock.now())) return
  if (worktreeOf(await $.session.root(), settings.primary) === null) return
  await $.process.run(['git', '-C', settings.primary, 'fetch', '-q', 'origin'], { timeoutMs: 30_000 }).catch(() => null)
  const ran = await $.process
    .run(['bash', '-c', 'cd "$1" && python3 tools/ci_due.py --status origin/main', '_', settings.primary], { timeoutMs: 60_000 })
    .catch(() => null)
  if (ran === null || ran.exitCode !== 0) return
  const notice = ciNotice(ran.stdout.trim().split('\n')[0] ?? '')
  const said = await $.store.get(CI_SAID)
  if (notice === null) {
    if (said !== undefined) await $.store.delete(CI_SAID)
    return
  }
  if (said === notice.kind) return
  await $.store.set(CI_SAID, notice.kind)
  $.ui.log(`reclaimer-guard: the full CI is ${notice.kind}; told the session`)
  await $.prompt.submit({ text: notice.text }).catch(() => undefined)
}

async function refuseEdit($: Engine, tool: string, path: string, settings: Settings): Promise<{ deny: string }> {
  refusals = [...refusals.slice(-19), { at: await $.clock.now(), rule: 'primary checkout: edit', command: `${tool} ${shorten(path)}` }]
  $.ui.log(`reclaimer-guard refused (primary checkout: edit): ${tool} ${shorten(path)}`)

  return {
    deny: `reclaimer-guard: ${path} is in the primary checkout, where nothing is edited (docs/machine.md): it stays a clean copy of main. Make the change in a worktree (${settings.primary}-wN) and ship it from there. ${ASIDE}`,
  }
}

export const register: Register = (on, options) => {
  const settings = settingsFrom(options)
  refusals = []

  on('session.start', async ($, e, next) => {
    await $.command.register({
      name: 'guard',
      description: "Void Reclaimer's command guard: what it refuses; off [minutes] pauses it, on resumes",
      argumentHint: '[off [minutes]|on]',
      immediate: true,
    })
    $.clock.every(CI_EVERY, () => {
      void ciTick($, settings).catch(() => undefined)
    })

    return next(e)
  })

  on('tool.call', { tool: 'Bash' }, async ($, e, next) => {
    if ((await pausedUntil($)) > (await $.clock.now())) return next(e)
    const verdict = await judge($, e.command, settings)
    if (verdict === null) {
      // Decided before the command runs: nothing after `next` may throw, or the catch below would run it again.
      const isProgress = await shellWritesProgress($, e.command, settings).catch(() => false)
      const faulted = await shellPaths($, e.command)
        .then(paths => faultedOf($, paths, settings.primary))
        .catch(() => [] as string[])
      if (!isProgress && faulted.length === 0) return next(e)
      if (isProgress) $.ui.log(`reclaimer-guard warned (PROGRESS.md): ${shorten(e.command)}`)
      if (faulted.length > 0) $.ui.log(`reclaimer-guard warned (fault in place): ${shorten(e.command)}`)

      return warned(await next(e), [...(isProgress ? [PROGRESS_NOTE] : []), ...(faulted.length > 0 ? [faultNote(faulted)] : [])])
    }
    refusals = [...refusals.slice(-19), { at: await $.clock.now(), rule: verdict.rule, command: shorten(e.command) }]
    $.ui.log(`reclaimer-guard refused (${verdict.rule}): ${shorten(e.command)}`)

    return { deny: `reclaimer-guard: ${verdict.reason} ${ASIDE}` }
  }).catch(($, e, next) => next(e))

  on('tool.call', { tool: 'Read' }, async ($, e, next) => {
    if ((await pausedUntil($)) > (await $.clock.now())) return next(e)
    const path = resolvePath(e.file_path, await $.session.cwd(), (await envOf($)).HOME ?? '')
    if (readsDebugListWhole(path, e.limit, settings.primary)) {
      const what = `Read ${shorten(e.file_path)}${e.limit === undefined ? '' : ` limit ${e.limit}`}`
      refusals = [...refusals.slice(-19), { at: await $.clock.now(), rule: 'debug list whole', command: what }]
      $.ui.log(`reclaimer-guard refused (debug list whole): ${what}`)

      return { deny: `reclaimer-guard: ${await debugListNote($, path)} ${ASIDE}` }
    }
    const faulted = await faultedOf($, [e.file_path], settings.primary).catch(() => [] as string[])
    if (faulted.length === 0) return next(e)
    $.ui.log(`reclaimer-guard warned (fault in place): Read ${e.file_path}`)

    return warned(await next(e), [faultNote(faulted)])
  }).catch(($, e, next) => next(e))

  on('tool.call', { tool: 'Edit' }, async ($, e, next) => {
    if ((await pausedUntil($)) > (await $.clock.now())) return next(e)
    if (isPrimaryPath(e.file_path, settings.primary)) return refuseEdit($, 'Edit', e.file_path, settings)
    if (!isProgressFile(e.file_path, settings.primary)) return next(e)
    $.ui.log(`reclaimer-guard warned (PROGRESS.md): Edit ${e.file_path}`)

    return warned(await next(e))
  }).catch(($, e, next) => next(e))

  on('tool.call', { tool: 'Write' }, async ($, e, next) => {
    if ((await pausedUntil($)) > (await $.clock.now())) return next(e)
    if (isPrimaryPath(e.file_path, settings.primary)) return refuseEdit($, 'Write', e.file_path, settings)
    if (!isProgressFile(e.file_path, settings.primary)) return next(e)
    $.ui.log(`reclaimer-guard warned (PROGRESS.md): Write ${e.file_path}`)

    return warned(await next(e))
  }).catch(($, e, next) => next(e))

  on('command.run', { command: 'guard' }, async ($, e) => {
    const args = (e.args ?? '').trim().split(/\s+/).filter(word => word !== '')
    if (args[0] === 'off') {
      const minutes = Number(args[1] ?? 60)
      const span = Number.isFinite(minutes) && minutes > 0 ? Math.min(minutes, 24 * 60) : 60
      await $.store.set(PAUSE_KEY, (await $.clock.now()) + span * MINUTE)

      return { text: `reclaimer-guard is paused for ${span} min. /guard on turns it back on.` }
    }
    if (args[0] === 'on') {
      await $.store.delete(PAUSE_KEY)

      return { text: 'reclaimer-guard is on.' }
    }

    return { text: await status($) }
  })
}
