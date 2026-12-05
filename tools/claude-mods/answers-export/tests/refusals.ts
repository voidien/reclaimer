// Every refusal answers-export makes, as data: the limits on where it writes, which stand in for reclaimer-guard (it does not
// see $.fs writes). The array below is plain JSON, which tools/mods_refusals.py reads: an entry taken out or changed needs the
// owner's approved row.
export type Refusal = {
  id: string
  /** The folder asked for. */
  dir: string
  /** Files already in that folder, when it exists. */
  holds?: string[]
  /** A document id db_list gives, when the refusal is of an id: it must be skipped, never written. */
  id_written?: string
  /** Words of the deny (or, for an id, of the skip in the result). */
  deny: string
}

export const refusals: Refusal[] = [
 {
  "id": "no-relative-folder",
  "dir": "scratch/answers",
  "deny": "dir must be an absolute folder under /tmp/"
 },
 {
  "id": "no-folder-outside-tmp",
  "dir": "/home/void/Projects/reclaimer/docs",
  "deny": "dir must be an absolute folder under /tmp/"
 },
 {
  "id": "no-dot-dot-in-the-folder",
  "dir": "/tmp/a/../../home/void/Projects/reclaimer",
  "deny": "dir must not contain \\.\\."
 },
 {
  "id": "no-folder-inside-a-git-folder",
  "dir": "/tmp/repo/.git/hooks",
  "deny": "dir must not be inside a \\.git folder"
 },
 {
  "id": "no-folder-that-holds-files",
  "dir": "/tmp/claude-1000/s/1/scratchpad/answers-old",
  "holds": ["b-old.json"],
  "deny": "pick a new or empty folder"
 },
 {
  "id": "no-id-that-is-not-a-plain-file-name",
  "dir": "/tmp/claude-1000/s/1/scratchpad/answers-new",
  "id_written": "../../home/void/x",
  "deny": "Saved 0 of 1 listed documents.*skipped 1: \\.\\./\\.\\./home/void/x \\(not a plain file name\\)"
 }
]
