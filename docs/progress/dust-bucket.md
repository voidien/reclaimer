## 2026-12-22: A Dust Bucket carries a pool of dust (`dust-bucket`)
- An iron bucket used on a pool of dust takes it up as a Dust Bucket, and that pours the pool again somewhere else, its kind kept: 10 dust each way, nothing made or lost.
- One item for every kind, a pack's too; the kind is on the stack (`void_reclaimer:dust_kind`, one no pack knows kept). Its name says it, "Dust Bucket (Metallic)", and the powder in it has the kind's colour.
- A click empties it into a Dust Tank or a Create Fluid Tank, or fills an iron bucket from one; Create's Spout fills and its Item Drain empties one, as with our other fluid buckets. The Dust Tank joined `#void_reclaimer:filled_by_click`, so any fluid container's click ends at the tank: a water bucket no longer pours beside it. With several kinds in the tank, the "no room" line names the held kind's amount.
- No recipe: it is filled, and costs the iron bucket. The creative tab and JEI list one of each kind.
- A pool is no longer outlined or mined as a solid block when you aim at it, as water is not: a click goes through to what is behind.
- It never pours into another pool, whose dust would be lost. A bucket or a pool with no kind gives nothing. A dispenser takes no pool up: vanilla's keeps only the item, not the kind.
- **Placeholder art:** the icon is NeoForge's bucket model with dust's own texture in it, tinted; listed in `tools/art/asset_list.py`.
- Tests: `DustBucketGameTests` (four: by hand across a save, no kind and a dispenser, a Dust Tank and a Fluid Tank by click, a real Spout and Item Drain), `DustBucketDataTest`. Each seen to fail (`tools/fault.py`): a bucket of the wrong kind, a pour into another pool, a pool no bucket's aim meets, a name without the kind, a bucket or a pool with no kind that gives dust, a dispenser that takes a pool, the Spout giving the wrong kind or finding no bucket, a container that lost its kind, the wrong tank in the "no room" line, the Dust Tank out of the tag, and the three data tests.
- Client look: the buckets of all five kinds and one no pack knows in the hotbar, each powder in its kind's colour (Metallic's grey is close to the bucket's own), their names in chat, and an empty bucket taking the ice pool up. Not seen in a client: pouring one (GameTest only), the creative tab and JEI entries, the Spout and the Item Drain.
- Known issues: none.

## Decisions pending (for the owner)
- (n1222y-q-dust-bucket-name) The bucket's name. Built: "Dust Bucket (Metallic)", "Dust Bucket (Comet Dust)". Choices: keep that (recommended: it reads right for every kind, a pack's too); or "Metallic Dust Bucket", which gives "Comet Dust Dust Bucket" unless that kind is renamed. It is in no shared `c:buckets/` tag, as the dust fluid is in none.
- (n1222y-q-dust-bucket-icon) The icon. Built: the placeholder above. Choices: keep it until the next art batch, then a drawn two-layer icon (recommended); or keep it for good.
- (n1222y-q-dust-bucket-dispenser) A dispenser and a pool of dust. Built: a dispenser with an iron bucket leaves the pool alone, and one with a Dust Bucket drops the item. Choices: keep that (recommended, a hose pulley already automates both); or teach the dispenser both.
- (n1222y-da-dust-tank-click) Decided alone: a click with any fluid container on a Dust Tank ends at the tank, moved or not, as on a Spout.
