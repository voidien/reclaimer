#!/usr/bin/env bash
# The checks to run before a merge, chosen from what this branch changed. The GameTest suites run side by side where the machine
# has room (tools/test-slots.sh). One line per check; the full log of a failure is in build/verify-<check>.log. Exit status 0 means push.
#
#   tools/verify.sh          what this branch needs
#   tools/verify.sh all      everything, whatever changed
#   tools/verify.sh tools    every tool test and no build, datagen or GameTests: for a fix of a tool; it never counts as a pass
#   tools/verify.sh quick    what this branch needs but the GameTests: while a change is being written, beside the GameTests of its own
#                            area (tools/gametest.sh main FILTER); it never counts as a pass
set -u
cd "$(dirname "$0")/.."
# Two runs in one checkout overwrite each other's logs and builds.
mkdir -p build
exec 8>build/verify.lock
flock -n 8 || { echo "another tools/verify.sh is running in this checkout" >&2; exit 2; }
[ ! -e .fault-backup.json ] && [ ! -e .fault-generated ] || { echo "a tools/fault.py fault may still be in this checkout: run python3 tools/fault.py --restore" >&2; exit 2; }
git fetch -q origin 2>/dev/null
base=$(git merge-base origin/main HEAD)
# The tree this run checks, taken now and only from a clean work tree: tools/verified_tree.sh records it as passed only if it is still the
# tree at the end with nothing written in between (a commit made during the run is not what was checked; n1203s-ship-skip-verified).
started=$(date +%s%N) tree=
[ -n "$(git status --porcelain)" ] || tree=$(git rev-parse 'HEAD^{tree}')
changed=$( { git diff --name-only "$base"; git ls-files --others --exclude-standard; } | sort -u)
mkdir -p build
start=$SECONDS
failed=0

run() { # name command...
    local name=$1 at=$SECONDS
    shift
    if "$@" > "build/verify-$name.log" 2>&1 8>&-; then
        echo "ok    $name $((SECONDS - at))s"
        # A warning, never a failure, when the main suite ran 20% over its week's median here, asked before this run's own line is in.
        [ "$name" != main ] || python3 tools/run_log.py slow main "$((SECONDS - at))"
        python3 tools/run_log.py append verify "$name" ok "$((SECONDS - at))" "build/verify-$name.log"
    else
        echo "FAIL  $name $((SECONDS - at))s, see build/verify-$name.log"
        python3 tools/run_log.py append verify "$name" fail "$((SECONDS - at))" "build/verify-$name.log"
        grep -aE "failed at|failed in game tick|error:|What went wrong" "build/verify-$name.log" | grep -v "DEBUG\|WARN" | cut -c1-200 | head -5
        if grep -aq "exit value 134\|fatal error has been detected" "build/verify-$name.log"; then echo "      the JVM crashed, not a test: run it again (docs/machine.md, \"JVM crash\")"; fi
        failed=1
        return 1
    fi
}

touches() { grep -qE "$1" <<< "$changed"; }

# The tool tests share nothing with each other, so they run VERIFY_JOBS at a time (4), each line printed as its test ends: one after
# another they held the heavy lock for ten minutes of a 25-minute "all" (2026-12-22). settle waits for those still running: before the
# datagen check and the GameTests, which nothing runs beside, and at the end. A test counts by the pass it writes down, so one that
# fails, or is killed and says nothing, fails the run.
mode=${1:-}
case "$mode" in '' | all | tools | quick) ;; *) echo "usage: tools/verify.sh [all|tools|quick]" >&2; exit 2 ;; esac
jobs_at_once=${VERIFY_JOBS:-4}
passed=build/verify-passed.txt
sides=0
: > "$passed"
every_tool() { [ "$mode" = all ] || [ "$mode" = tools ]; }
side() { # name command...
    while [ "$(jobs -rp | wc -l)" -ge "$jobs_at_once" ]; do wait -n; done
    sides=$((sides + 1))
    { run "$@" && echo "$1" >> "$passed"; } &
}
# One with a time limit of its own that the others would slow past it: nothing of ours runs beside it.
alone() { # name command...
    wait
    side "$@"
    wait
}
settle() {
    wait
    [ "$(wc -l < "$passed")" -eq "$sides" ] || failed=1
}
# The end of the tool tests' own part (tools/test_verify_order.py runs it).

# These paths cannot change server behaviour or generated data.
server=$(grep -Ev '^(src/test/|tools/|docs/|art/|src/main/java/com/voidreclaimer/client/|src/main/resources/assets/|.*\.md$)' <<< "$changed" || true)
code=$(grep -Ev '^(docs/|art/|.*\.md$)' <<< "$changed" || true)

# A default changed in the stale-config snapshot has its old value on ConfigStale's lists (known issue L218): ConfigStaleTest passes once
# the snapshot's line is set, entry or not. Seconds, so before the build.
if [ "${1:-}" = "all" ] || touches '^src/test/resources/(client_)?config_defaults\.txt|^tools/(config_stale_check|test_config_stale_check)'; then
    run config-stale bash -c "python3 tools/test_config_stale_check.py && python3 tools/config_stale_check.py $base"
fi
if [ "$mode" = all ] || { [ "$mode" != tools ] && [ -n "$code" ]; }; then
    run build ./gradlew build
fi
# A docs-only branch skips the build, but the unit tests read these: the instructions, the skills, and the lists tests hold the code to.
if { [ -z "$mode" ] || [ "$mode" = quick ]; } && [ -z "$code" ] && touches "$(cat tools/rule-files.txt)"; then
    run rules ./gradlew fastTest
fi
run recipes python3 tools/progression.py --check
# The list of known issues is built from a file per issue (owner, 2026-11-28): a hand edit of the list, or a file changed with the list
# not built again, fails here.
run known-issues python3 tools/known_issues.py --check
if every_tool || touches '^tools/(known_issues|test_known_issues)|^docs/known-issues'; then
    side known-issues-tool python3 tools/test_known_issues.py
fi
# The index of the found CC scripts is built from the scripts and LuaProgramsTest, and CC_PERIPHERALS.md's table of them is held to it
# (n1201c-found-scripts-index): a script added, moved or broken with the index not built again, or the table not told, fails here.
run found-scripts python3 tools/found_scripts.py --check
if every_tool || touches '^tools/(found_scripts|test_found_scripts)'; then
    side found-scripts-tool python3 tools/test_found_scripts.py
fi
# A warning, never a failure (the owner's answer n1201a-d-big-docs, 2026-12-01): a range read brings a long line in whole, so a design doc
# line over 3,000 characters is named, in the design docs this branch changed, or in all of them for "all".
design=$(grep -E '^docs/design/[^/]+\.md$' <<< "$changed" || true)
if [ "${1:-}" = "all" ]; then
    python3 tools/long_lines.py
elif [ -n "$design" ]; then
    python3 tools/long_lines.py $design
fi
if every_tool || touches '^tools/(long_lines|test_long_lines)'; then
    side long-lines python3 tools/test_long_lines.py
fi
# The lookup reads the list's task index as tags, so a renamed command in the list can leave an index row naming nothing.
if every_tool || touches '^tools/(debug_lookup|test_debug_lookup)|^docs/debug-commands\.md'; then
    side debug-lookup python3 tools/test_debug_lookup.py
fi
if every_tool || touches '^tools/(gametest_spot|test_gametest_spot)\.py'; then
    side gametest-spot python3 tools/test_gametest_spot.py
fi
# The CC wiki reads the peripherals, the events, the ROM's Lua and the page, so a change to any of them runs its tests (and the guide's check).
if every_tool || touches '^tools/(cc_wiki|test_cc_wiki|wiki_look)|^docs/cc/|^docs/CC_PERIPHERALS\.md|^src/main/java/com/voidreclaimer/compat/(cc|functions)/|^src/main/resources/data/computercraft/|^docs/wiki/hidden\.txt|^src/generated/resources/assets/void_reclaimer/lang/en_us\.json'; then
    side cc-wiki python3 tools/test_cc_wiki.py
fi
# Reclaimer's Handbook reads the lang, the recipes, the order of play, its intros and the models, so a change to any of them runs its tests (and --check).
if every_tool || touches '^tools/(mod_wiki|test_mod_wiki|progression|cc_wiki|wiki_look)\.py|^docs/wiki/|^src/main/templates/META-INF/neoforge\.mods\.toml|^docs/progression\.md|^src/generated/resources/assets/void_reclaimer/lang/en_us\.json|^src/(main|generated)/resources/assets/void_reclaimer/models/|^src/generated/resources/data/void_reclaimer/(recipe|loot_table)/'; then
    side mod-wiki python3 tools/test_mod_wiki.py
    side wiki-look python3 tools/test_wiki_look.py
fi
if every_tool || touches '^tools/(integration_report|test_integration_report)|^docs/design/ships-and-stations\.md'; then
    side integration-report python3 tools/test_integration_report.py
fi
if every_tool || touches '^tools/(merge_lines|test_merge_lines)|^\.gitattributes'; then
    side merge-lines python3 tools/test_merge_lines.py
fi
if every_tool || touches '^tools/(squash\.sh|test_squash)'; then
    side squash-tool python3 tools/test_squash.py
fi
if every_tool || touches '^tools/(old_wording|test_old_wording)'; then
    side old-wording python3 tools/test_old_wording.py
fi
if every_tool || touches '^tools/(progression|test_progression)'; then
    side recipes-tool python3 tools/test_progression.py
fi
if every_tool || touches '^tools/(client-test/lagproxy|client-test/mp\.sh|test_lagproxy)'; then
    side lag-proxy python3 tools/test_lagproxy.py
fi
if every_tool || touches '^tools/(client-test/stall|client-test/mp\.sh|test_stall)'; then
    side stall python3 tools/test_stall.py
fi
if every_tool || touches '^tools/(client-test/check_held|client-test/mp\.sh|test_check_held)'; then
    side check-held python3 tools/test_check_held.py
fi
if every_tool || touches '^tools/(client-test/check_pick|client-test/check_held\.py|client-test/mp\.sh|test_check_pick)'; then
    side check-pick python3 tools/test_check_pick.py
fi
if every_tool || touches '^tools/(owed_looks|test_owed_looks)'; then
    side owed-looks python3 tools/test_owed_looks.py
fi
if every_tool || touches '^tools/(pack/|test_cf_pack)|^gradle\.properties|^src/main/templates/META-INF/neoforge\.mods\.toml'; then
    side cf-pack python3 tools/test_cf_pack.py
fi
if every_tool || touches '^tools/(pack/|test_server_home)'; then
    side server-home python3 tools/test_server_home.py
fi
if every_tool || touches '^tools/(pack/|test_wg_home)'; then
    side wg-home python3 tools/test_wg_home.py
fi
if every_tool || touches '^tools/(client-test/check_held_loop|test_check_held_loop)'; then
    side check-held-loop python3 tools/test_check_held_loop.py
fi
if every_tool || touches '^tools/(region_stats|test_region_stats)'; then
    side region-stats python3 tools/test_region_stats.py
fi
if every_tool || touches '^tools/(reachability|test_reachability)|^docs/reachability'; then
    side reachability python3 tools/test_reachability.py
fi
# The pace estimator reads reachability's readers and the rates file debug pace writes (its sample is shared with PaceTallyTest).
if every_tool || touches '^tools/(pace|test_pace|reachability|progression)\.py|^src/test/resources/pace-rates-sample\.json'; then
    side pace-tool python3 tools/test_pace.py
fi
# A count on the page that fell from main's (n1217q-idea-reach-count-verify): a false hole sat there 8 days once. REACH_DROP_OK=1 for a meant drop.
if [ "${1:-}" != "all" ] && touches '^docs/reachability\.md'; then
    side reachability-drop python3 tools/reachability.py --check-drop origin/main
fi
# Before the GameTests, not after (the owner's answer of 2026-11-26, t1126b-datagen-first): a stale generated file stopped a ship ten minutes in,
# after the build and both GameTest suites, for one line a hand edit of the lang file had missed. The check is quick and needs only the compiled
# code, so a stale file now fails here and the slot is not spent on the suites first.
# Datagen reads built-in maps all over the code (Milestones.BUILTIN, DustKinds.BUILTIN, Pylons.BUILT_IN, ...), so any server-side change
# can change its output: the check is about ten seconds, cheaper than a stale data file found on main.
settle
if [ "$mode" = all ] || { [ "$mode" != tools ] && { [ -n "$server" ] || touches '^src/main/java/com/voidreclaimer/(datagen|registry)/|^src/generated/'; }; }; then
    # A cache line for a file a checkout or merge has since changed would make runData skip that file, and a stale file pass.
    python3 tools/datagen_cache.py >/dev/null
    run data timeout 300 ./gradlew runData
    if ! git diff --quiet -- src/generated; then echo "FAIL  runData changed src/generated: commit it"; failed=1; fi
fi
if every_tool || touches '^(tools/art/|docs/art/|src/main/resources/assets/void_reclaimer/(geo|models|animations|textures)/)'; then
    side art bash -c 'python3 tools/art/test_rd_generate.py && python3 tools/art/pictures/make_pictures.py --check && python3 tools/art/test_rig_check.py && python3 tools/art/test_anim_slice.py && python3 tools/art/test_inspect_drop.py && python3 tools/art/test_art_page.py && python3 tools/art/plates/make_plates.py --check && python3 tools/art/markings/make_markings.py --check && python3 tools/art/faces/make_faces.py --check && python3 tools/art/faces/make_icons.py --check && node tools/art/models/test_models.js'
fi
if every_tool || touches '^tools/(verified|test_verified|land|test_land|ship|test_ship|ci_due|test_ci_due|old_wording|closes_check|look_guard)'; then
    side verified bash -c 'bash tools/test_verified.sh && bash tools/test_land.sh && bash tools/test_ship.sh && python3 tools/test_ci_due.py'
fi
if every_tool || touches '^tools/(ci_reset|test_ci_reset|ci_due)'; then
    side ci-reset python3 tools/test_ci_reset.py
fi
if every_tool || touches '^tools/(ci_gh|test_ci_gh|ci_reset)'; then
    side ci-gh python3 tools/test_ci_gh.py
fi
if every_tool || touches '^tools/decision-page/'; then
    side decision-page python3 tools/decision-page/test_build.py
fi
if every_tool || touches '^tools/relic_templates|/structure/relic/'; then
    side relics python3 tools/relic_templates.py --check
fi
if every_tool || touches '^tools/(client-test/probe|test_client_probe)'; then
    side client-probe bash tools/test_client_probe.sh
fi
if every_tool || touches '^tools/(datagen_cache|test_datagen_cache)'; then
    side datagen-cache python3 tools/test_datagen_cache.py
fi
if every_tool || touches '^tools/(verify|test_verify_order)'; then
    side verify-order python3 tools/test_verify_order.py
fi
if every_tool || touches '^tools/(light|test_light)'; then
    side light bash tools/test_light.sh
fi
if every_tool || touches '^tools/(gametest-warm|heavy|test_heavy|test_warm_weight)'; then
    side warm-weight bash -c 'bash tools/test_warm_weight.sh && bash tools/test_heavy.sh'
fi
if every_tool || touches '^tools/(spots-first|test_spots_first|heavy)'; then
    side spots-first bash tools/test_spots_first.sh
fi
if every_tool || touches '^tools/(install-mods|test_install_mods|mods_refusals|test_mods_refusals|claude-mods/)'; then
    side install-mods bash tools/test_install_mods.sh
    # No refusal a mod makes is taken out or loosened without the owner's approved row (tools/mods_refusals.py), and the mods' own
    # tests pass, the one that holds every listed refusal among them.
    side mods-refusals bash -c 'python3 tools/test_mods_refusals.py && python3 tools/mods_refusals.py origin/main'
    # Alone: claude plugin test stops a test at 5 s, and the one that tries every hidden command takes about 4 by itself (2026-12-23:
    # 5.5 s beside three others, twice in two runs).
    alone mods-tests bash -c 'command -v claude >/dev/null || { echo "claude is not on the PATH: the mods tests cannot run"; exit 1; }
        for mod in tools/claude-mods/*/; do claude plugin test "$mod" || exit 1; done'
fi
if every_tool || touches '^tools/(ci-lanes|test_ci_lanes|ci-local|restart-batch)'; then
    side ci-lanes bash tools/test_ci_lanes.sh
fi
if every_tool || touches '^tools/(restart-batch|test_restart_batch|restart-test)'; then
    side restart-batch bash tools/test_restart_batch.sh
fi
if every_tool || touches '^tools/(gametest\.sh|test_gametest\.sh|test-slots|fault\.py)'; then
    side gametest-tool bash tools/test_gametest.sh
fi
# build.gradle too: fault.py reads the slow unit tests' list from it (a move of that list turned main red, 2026-12-25).
if every_tool || touches '^(tools/(fault|test_fault)|build\.gradle$)'; then
    side fault python3 tools/test_fault.py
fi
if every_tool || touches '^tools/(client-test/pseudo_locale|test_pseudo_locale|client-test/quick)'; then
    side pseudo-locale python3 tools/test_pseudo_locale.py
fi
if every_tool || touches '^tools/(client-test/quick|test_quick_ccput)'; then
    side quick-ccput python3 tools/test_quick_ccput.py
fi
if every_tool || touches '^tools/(client-test/xt|test_xt_keys)'; then
    side xt-keys python3 tools/test_xt_keys.py
fi
if every_tool || touches '^tools/(client-test/look_regress|test_look_regress)'; then
    side look-regress python3 tools/test_look_regress.py
fi
if every_tool || touches '^tools/(perf_ab|perf-ab|bench_report|client-test/perf_diff|test_perf_ab)'; then
    side perf-ab python3 tools/test_perf_ab.py
fi
if every_tool || touches '^tools/(parked_report|test_parked_report)'; then
    side parked-report python3 tools/test_parked_report.py
fi
if every_tool || touches '^tools/(client-test/quick|test_quick_gui)'; then
    side quick-gui python3 tools/test_quick_gui.py
fi
if every_tool || touches '^tools/(client-test/quick|test_quick_leftovers)'; then
    side quick-leftovers python3 tools/test_quick_leftovers.py
fi
if every_tool || touches '^tools/(client-test/quick|test_quick_measure)'; then
    side quick-measure python3 tools/test_quick_measure.py
fi
if every_tool || touches '^tools/(client-test/quick|test_quick_wait)'; then
    side quick-wait python3 tools/test_quick_wait.py
fi
if every_tool || touches '^tools/(client-test/quick|client-test/vrrun|client-test/cc_text|test_quick_ccrun)'; then
    side quick-ccrun python3 tools/test_quick_ccrun.py
fi
if every_tool || touches '^tools/(client-test/look_lib|test_look_goggles)'; then
    side look-goggles python3 tools/test_look_goggles.py
fi
if every_tool || touches '^tools/(client-test/jfr|test_jfr_top)'; then
    side jfr-top python3 tools/test_jfr_top.py
fi
if every_tool || touches '^tools/(client-test/quick|test_quick_seed)'; then
    side quick-seed python3 tools/test_quick_seed.py
fi
if every_tool || touches '^tools/(client-test/quick|client-test/hud_setup|test_quick_hud)'; then
    side quick-hud python3 tools/test_quick_hud.py
fi
if every_tool || touches '^(tools/(client-test/perf|test_perf_diff)|src/main/java/com/voidreclaimer/debug/TestScenes\.java)'; then
    side perf-sweep python3 tools/test_perf_diff.py
fi
if every_tool || touches '^tools/(client-test/ab_swap|client-test/ab\.sh|test_ab_swap)'; then
    side ab-swap python3 tools/test_ab_swap.py
fi
if every_tool || touches '^tools/(ci_post|test_ci_post|ci-local)'; then
    side ci-post python3 tools/test_ci_post.py
fi
if every_tool || touches '^tools/(run_log|test_run_log)'; then
    side run-log python3 tools/test_run_log.py
fi
if every_tool || touches '^tools/(bench|test_bench_report)'; then
    side bench-report python3 tools/test_bench_report.py
fi
if every_tool || touches '^tools/(stretch-status|test_stretch_status)'; then
    side stretch-status python3 tools/test_stretch_status.py
fi
if every_tool || touches '^tools/(test_)?progress_fold|^docs/progress/|^tools/verify\.sh$'; then
    side progress python3 tools/test_progress_fold.py
fi
# The branch's own notes, read as tools/ship.sh reads them (progress_fold.py --check), now, while the branch can still be edited, not
# first while ship.sh lands it (n1203s-i-ki-file-check-in-verify): a known issue with no file in docs/known-issues/ (rule 6), and a
# note the fold would refuse. A warning, never a failure here: ship.sh's own --check still stops a note the fold would refuse.
notes=$(grep -E '^docs/progress/[^/]+\.md$' <<< "$changed" | grep -v '/README\.md$' || true)
notes=$(for note in $notes; do [ ! -f "$note" ] || echo "$note"; done)
if [ -n "$notes" ]; then
    said=$(python3 tools/progress_fold.py --check $notes 2>&1) || said="$said
tools/ship.sh will stop on the note named above until it is fixed"
    [ -z "$said" ] || sed 's/^/warn  notes: /' <<< "$said"
fi
# ideas_built.py reads the answers and the ideas' ids through progress_fold.py (n1201a-n-ideas-prune).
if every_tool || touches '^tools/(test_)?(ideas_built|progress_fold)'; then
    side ideas-built python3 tools/test_ideas_built.py
fi
if every_tool || touches '^tools/(test_)?plan_progress'; then
    side plan-progress python3 tools/test_plan_progress.py
fi
if every_tool || touches '^tools/(mission/|test_mission)'; then
    side mission-collect python3 tools/test_mission_collect.py
    side mission-server python3 tools/test_mission_server.py
    side mission-timeline python3 tools/test_mission_timeline.py
    side mission-look python3 tools/test_mission_look.py
    side mission-phone-width python3 tools/test_mission_phone_width.py
    side mission-sections python3 tools/test_mission_sections.py
    side mission-summaries python3 tools/test_mission_summaries.py
fi
settle
# The GameTests last, and only when every check above passed (the owner, 2026-12-26): in the week before, 27 of 218 runs with the suites
# failed on a quick check alone, about 6 hours of runs that could not count whatever the suites said.
if [ "$mode" = tools ] || [ "$mode" = quick ]; then
    :
elif [ "$mode" != all ] && [ -z "$server" ]; then
    echo "skip  GameTests: nothing here reaches the server (tools/ci-local.sh runs them on main after the merge)"
elif [ "$failed" != 0 ]; then
    echo "skip  GameTests: a check above failed, fix that first"
elif [ "$(tools/test-slots.sh)" -gt 1 ]; then
    run main tools/gametest.sh main &
    main=$!
    run aero tools/gametest.sh aero &
    aero=$!
    wait "$main" || failed=1
    wait "$aero" || failed=1
else
    run main tools/gametest.sh main
    run aero tools/gametest.sh aero
fi
# The end of the GameTests' part (tools/test_verify_order.py runs it).
echo "done in $((SECONDS - start))s"
if [ "$mode" = tools ] || [ "$mode" = quick ]; then
    echo "$([ "$mode" = tools ] && echo "the tool tests only" || echo "no GameTests"): tools/land.sh still asks for a whole run"
    exit $failed
fi
# One line for the whole run too: a red cycle on a branch is then a "fail" line followed by an "ok" line (tools/run_log.py read).
python3 tools/run_log.py append verify all "$([ "$failed" = 0 ] && echo ok || echo fail)" "$((SECONDS - start))"
# What tools/land.sh asks about. Only a clean tree counts: a passing run of uncommitted work says nothing about a commit.
if [ "$failed" = 0 ] && [ -z "$(git status --porcelain -- src tools .github build.gradle gradle.properties docs/known-issues docs/known-issues.md)" ]; then
    git rev-parse HEAD >> "$(git rev-parse --git-common-dir)/void-reclaimer-verified"
    # The passing tree too, so tools/ship.sh skips a second run of the same tree (tools/verified_tree.sh; n1203s-ship-skip-verified).
    [ -z "$tree" ] || [ -z "$base" ] || bash tools/verified_tree.sh record "$([ "${1:-}" = "all" ] && echo all || echo branch)" "$base" "$tree" "$started"
fi
exit $failed
