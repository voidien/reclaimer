// Reads a Bash tool command as the simple commands it runs, each with the
// directory it runs in. A best effort, not a shell: quotes, heredocs, `cd`,
// `git -C`, `bash -c` and plain `NAME=value` variables are followed; a
// directory it cannot place is '?'.

export type Segment = {
  /** The simple command, prefixes such as `timeout 600` and `env` dropped. */
  text: string
  /** Where it runs, absolute, or '?' when a variable it cannot read hides it. */
  dir: string
}

/** Values for the variables a command uses without setting (HOME, CLAUDE_JOB_DIR). */
export type Env = Readonly<Record<string, string>>

type Lifted = { outer: string; scripts: string[] }

const PREFIX =
  /^(?:(?:then|do|else|elif|if|while|until|!|time|exec|nohup|command|builtin|\{)\s+|env(?:\s+-\S+)*\s+|timeout\s+(?:-\S+\s+)*\S+\s+|[A-Za-z_]\w*=(?:'[^']*'|"[^"]*"|\S*)\s+)+/
// A shell that reads the heredoc itself: `bash <<EOF`, `cd x && bash -s <<EOF`.
const READ_BY_SHELL = /(^|[\s/|;&(])(bash|sh|zsh)(\s+-\S+)*\s*$/
const SCRIPT = /^__guard_script_(\d+)__$/
const MAX_DEPTH = 4

function escape(text: string): string {
  return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

export function unquote(word: string): string {
  return word.replace(/^(['"])(.*)\1$/, '$2')
}

type Split = { parts: string[]; openAt: number }

// Splits on ; & && | || newlines, parentheses, backticks and $( outside quotes.
function splitOnce(command: string): Split {
  const parts: string[] = []
  let current = ''
  let quote: string | null = null
  let openAt = -1
  for (let i = 0; i < command.length; i += 1) {
    const c = command[i] ?? ''
    if (quote !== null) {
      current += c
      if (c === '\\' && quote === '"' && i + 1 < command.length) current += command[++i]
      else if (c === quote) quote = null
      continue
    }
    if (c === "'" || c === '"') {
      quote = c
      openAt = i
      current += c
      continue
    }
    if (c === '\\' && i + 1 < command.length) {
      current += c + command[++i]
      continue
    }
    if (c === '#' && (current === '' || /\s$/.test(current))) {
      while (i + 1 < command.length && command[i + 1] !== '\n') i += 1
      continue
    }
    // Redirections such as 2>&1 and &> are not separators.
    if (c === '&' && (command[i - 1] === '>' || command[i + 1] === '>')) {
      current += c
      continue
    }
    if (c === '$' && command[i + 1] === '{') {
      const close = command.indexOf('}', i)
      const end = close === -1 ? command.length - 1 : close
      current += command.slice(i, end + 1)
      i = end
      continue
    }
    if (c === '$' && command[i + 1] === '(') {
      parts.push(current)
      current = ''
      i += 1
      continue
    }
    if (';&|()`\n'.includes(c)) {
      parts.push(current)
      current = ''
      continue
    }
    current += c
  }
  parts.push(current)

  return { parts: parts.map(part => part.trim()).filter(part => part !== ''), openAt: quote === null ? -1 : openAt }
}

// A quote that never closes (an apostrophe in prose) is read as a plain
// character, so it cannot swallow the commands after it.
export function splitCommands(command: string): string[] {
  let text = command
  for (let attempt = 0; attempt < 12; attempt += 1) {
    const { parts, openAt } = splitOnce(text)
    if (openAt === -1) return parts
    text = `${text.slice(0, openAt)} ${text.slice(openAt + 1)}`
  }

  return splitOnce(text).parts
}

/** A simple command without its `timeout 600`, `env`, `VAR=value` and similar prefixes. */
export function stripped(part: string): string {
  return part.replace(PREFIX, '').trim()
}

// Whether a later part of the command runs the file a heredoc was written to.
function runsFile(rest: string, file: string): boolean {
  const base = file.split('/').pop() ?? file
  if (base === '' || base.includes('$')) return false
  const runs = new RegExp(`^(?:(?:bash|sh|zsh|source|\\.)\\s+(?:-\\S+\\s+)*)?["']?[^\\s"']*${escape(base)}["']?(\\s|$)`)

  return splitCommands(rest).some(part => runs.test(stripped(part)))
}

// Heredoc bodies are data unless a shell reads them (`bash <<EOF`) or the
// command runs the file they are written to (`cat > x.sh <<'EOF' … bash x.sh`):
// those bodies are lifted out as scripts, read on their own, with their own
// heredocs handled the same way (a python heredoc inside one is data).
export function liftHeredocs(command: string, scripts: string[] = []): Lifted {
  const lines = command.split('\n')
  const out: string[] = []
  for (let i = 0; i < lines.length; i += 1) {
    const line = lines[i] ?? ''
    out.push(line)
    const found = /(^|[^<])<<(-?)\s*(['"]?)([A-Za-z_][\w.-]*)\3/.exec(line)
    if (found === null) continue
    const end = found[4] ?? ''
    const isTabbed = found[2] === '-'
    const body: string[] = []
    let j = i + 1
    for (; j < lines.length; j += 1) {
      const text = lines[j] ?? ''
      if ((isTabbed ? text.replace(/^\t+/, '') : text).trim() === end) break
      body.push(text)
    }
    const before = line.slice(0, found.index + (found[1] ?? '').length)
    const file = />\s*(['"]?)([^\s'";&|<>]+)\1/.exec(line)?.[2]
    const isRun = READ_BY_SHELL.test(before) || (file !== undefined && runsFile(lines.slice(j + 1).join('\n'), file))
    if (isRun) {
      const nested = liftHeredocs(body.join('\n'), scripts)
      scripts.push(nested.outer)
      out.push(`__guard_script_${scripts.length - 1}__`)
    }
    i = j
  }

  return { outer: out.join('\n'), scripts }
}

export function resolvePath(path: string, from: string, home: string): string {
  if (path.startsWith('~') && home === '') return '?'
  if (from === '?' && !path.startsWith('/') && !path.startsWith('~')) return '?'
  const raw = path.startsWith('~') ? home + path.slice(1) : path.startsWith('/') ? path : `${from}/${path}`
  const out: string[] = []
  for (const piece of raw.split('/')) {
    if (piece === '' || piece === '.') continue
    if (piece === '..') out.pop()
    else out.push(piece)
  }

  return `/${out.join('/')}`
}

function walk(command: string, start: string, env: Env, scripts: readonly string[], inherited: ReadonlyMap<string, string>, depth: number): Segment[] {
  const vars = new Map(inherited)
  const home = env.HOME ?? ''
  const expand = (text: string) =>
    text.replace(/\$\{([A-Za-z_]\w*)\}|\$([A-Za-z_]\w*)/g, (whole, a: string | undefined, b: string | undefined) => {
      const name = a ?? b ?? ''

      return vars.get(name) ?? env[name] ?? whole
    })
  const found: Segment[] = []
  let dir = start
  for (const raw of splitCommands(command)) {
    // A part of nothing but assignments sets shell variables for later parts.
    if (/^([A-Za-z_]\w*=(?:'[^']*'|"[^"]*"|[^\s'"]*)\s*)+$/.test(raw)) {
      for (const m of raw.matchAll(/([A-Za-z_]\w*)=('[^']*'|"[^"]*"|[^\s'"]*)/g)) {
        const value = m[2] ?? ''
        vars.set(m[1] ?? '', value.startsWith("'") ? unquote(value) : expand(unquote(value)))
      }
      continue
    }
    const text = stripped(expand(raw))
    if (text === '' || /^(\}|fi|done|esac)$/.test(text)) continue
    const script = SCRIPT.exec(text)
    if (script !== null) {
      // A script runs where it is run and leaves the caller's directory alone.
      if (depth < MAX_DEPTH) found.push(...walk(scripts[Number(script[1])] ?? '', dir, env, scripts, vars, depth + 1))
      continue
    }
    const inline = /^(?:bash|sh|zsh)\s+(?:-[a-z]+\s+)*-c\s+(['"])([\s\S]*)\1(?:\s|$)/.exec(text)
    if (inline !== null && depth < MAX_DEPTH) {
      found.push(...walk(inline[2] ?? '', dir, env, scripts, vars, depth + 1))
      continue
    }
    const cd = /^(?:cd|pushd)(?:\s+(?:-[LP]\s+)?(\S+))?\s*$/.exec(text)
    if (cd !== null) {
      const target = cd[1] === undefined ? '~' : unquote(cd[1])
      dir = target.includes('$') || target === '-' ? '?' : resolvePath(target, dir, home)
      continue
    }
    const gitC = /^git\s+-C\s+(\S+)/.exec(text)
    const at = gitC === null ? dir : gitC[1]?.includes('$') ? '?' : resolvePath(unquote(gitC[1] ?? '.'), dir, home)
    found.push({ text, dir: at })
  }

  return found
}

export function segments(command: string, start: string, env: Env): Segment[] {
  const { outer, scripts } = liftHeredocs(command)

  return walk(outer, start, env, scripts, new Map(), 0)
}

/** The command as it runs: heredoc data dropped, kept scripts appended. */
export function runnableText(command: string): string {
  const { outer, scripts } = liftHeredocs(command)

  return [outer, ...scripts].join('\n')
}
