area: Black holes
status: open
checked: 2026-12-19

Left over from rejoin-carried-drift-out: the server applies vanilla gravity to a hovering guest between their client's move packets, so the server's copy of them sinks while the client says they hover; with rejoin-disarm the logout reads the client's last report, but the server's copy still drifts during the hold until the resend lands, and nothing measures how far. Look with mp.sh and the `[crew away]` log lines. (`rejoin-server-gravity-between-packets`, 2026-12-19)
