area: Tests and tools (GameTest harness, CI, scripts)
checked: 2026-12-16
reachable: no

`quick.sh ccrun` prints CC's drawing characters (the frame round an error's source line, codes 128 to 159) as CC's own bytes, not UTF-8, so a terminal shows them as odd marks; the words around them read right. (quick-ccrun, 2026-12-15)
