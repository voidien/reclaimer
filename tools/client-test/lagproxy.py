#!/usr/bin/env python3
"""tools/client-test/lagproxy.py: a TCP proxy that holds every byte back a set time each way, so a multiplayer check runs under real lag.

    python3 -I tools/client-test/lagproxy.py LISTEN_PORT TARGET_PORT DELAY_MS [JITTER_MS]

Listens on localhost:LISTEN_PORT and forwards each connection to localhost:TARGET_PORT. Every chunk read in either direction is sent on
DELAY_MS milliseconds after it arrived (one-way delay, so a round trip is twice that), plus up to JITTER_MS more, drawn per chunk but never
reordering: a chunk never leaves before the one read ahead of it (a late chunk holds back the ones after it). `tools/client-test/mp.sh lag MS` starts it between the clients and the
dedicated server (mp-lag, 2026-12-11), since the held-player fixes of 12-11 only show under lag a loopback connection never has.
"""
import asyncio
import random
import sys
import time


async def pipe(reader, writer, delay, jitter):
    """Copies reader to writer, each chunk held until its own time; one sender takes them in turn, so they never reorder."""
    queue = asyncio.Queue()

    async def send():
        while True:
            due, data = await queue.get()
            if data is None:
                break
            wait = due - time.monotonic()
            if wait > 0:
                await asyncio.sleep(wait)
            writer.write(data)
            await writer.drain()
        try:
            writer.write_eof()
        except (OSError, RuntimeError):
            pass

    sender = asyncio.ensure_future(send())
    try:
        while True:
            data = await reader.read(65536)
            due = time.monotonic() + delay + (random.random() * jitter if jitter > 0 else 0.0)
            if not data:
                await queue.put((due, None))
                break
            await queue.put((due, data))
        await sender
    except (ConnectionError, OSError):
        sender.cancel()
        writer.close()


def handler(target_port, delay, jitter):
    async def handle(client_reader, client_writer):
        try:
            server_reader, server_writer = await asyncio.open_connection('127.0.0.1', target_port)
        except OSError as e:
            print('lagproxy: no server on %d: %s' % (target_port, e), file=sys.stderr, flush=True)
            client_writer.close()
            return
        await asyncio.gather(pipe(client_reader, server_writer, delay, jitter),
                             pipe(server_reader, client_writer, delay, jitter), return_exceptions=True)
        # Each side has had its half-close passed on; once both are done, the sockets go.
        server_writer.close()
        client_writer.close()
    return handle


async def serve(listen_port, target_port, delay_ms, jitter_ms=0, ready=None):
    server = await asyncio.start_server(handler(target_port, delay_ms / 1000.0, jitter_ms / 1000.0), '127.0.0.1', listen_port)
    print('lagproxy: localhost:%d -> localhost:%d, %d ms each way (+%d jitter)' % (listen_port, target_port, delay_ms, jitter_ms),
          flush=True)
    if ready is not None:
        ready.set()
    async with server:
        await server.serve_forever()


def main(argv):
    if len(argv) not in (4, 5):
        print(__doc__.strip().splitlines()[2].strip(), file=sys.stderr)
        return 2
    listen_port, target_port, delay_ms = int(argv[1]), int(argv[2]), int(argv[3])
    jitter_ms = int(argv[4]) if len(argv) == 5 else 0
    if delay_ms < 0 or jitter_ms < 0:
        print('lagproxy: delays are 0 or more', file=sys.stderr)
        return 2
    try:
        asyncio.run(serve(listen_port, target_port, delay_ms, jitter_ms))
    except KeyboardInterrupt:
        pass
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
