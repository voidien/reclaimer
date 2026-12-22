#!/usr/bin/env node
// node tools/art/models/test_models.js: the kit's own self-test, then every spec here against the game's files: a model changed by hand, or a spec
// changed without exporting it, is named. Compares the JSON's meaning and the pictures' pixels, not bytes. Writes nothing.
const fs = require("fs"), path = require("path"), cp = require("child_process");
const K = require("./kit/kit.js"), X = require("./kit/export.js"), C = require("./kit/check.js"), { decode } = require("./kit/png.js");
const self = cp.spawnSync(process.execPath, [path.join(__dirname, "kit/selftest.js")], { encoding: "utf8" });
let bad = 0; const say = s => { bad++; console.log("BAD  " + s); };
if (self.status) say("the kit's self-test\n" + self.stdout + self.stderr);
const plain = v => JSON.stringify(v), GAME = process.env.MODELS_GAME || C.GAME;
let seen = 0;
for (const [kind, id, file] of C.find(["*"])) {
  if (id === "example") continue;                       // the how-to's throwaway, never in the game
  const r = X.build(K.run(require(file), id, kind));
  if (!r.files) { say(`${kind}/${id}: refused: ${r.errors.join("; ")}`); continue; }
  for (const f of Object.keys(r.files)) {
    const g = path.join(GAME, f); seen++;
    if (!fs.existsSync(g)) { say(`${kind}/${id}: the game has no ${f}`); continue; }
    if (f.endsWith(".png")) { const a = decode(Buffer.from(r.files[f])), b = decode(fs.readFileSync(g)); if (a.w !== b.w || a.h !== b.h || Buffer.compare(Buffer.from(a.px), Buffer.from(b.px))) say(`${kind}/${id}: ${f} is not the picture its spec paints`); }
    else if (plain(JSON.parse(r.files[f])) !== plain(JSON.parse(fs.readFileSync(g, "utf8")))) say(`${kind}/${id}: ${f} is not what its spec makes`);
  }
}
console.log(bad ? `${bad} wrong` : `all well: ${seen} files of the game are what their specs make`); process.exitCode = bad ? 1 : 0;
