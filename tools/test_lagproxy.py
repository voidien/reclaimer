#!/usr/bin/env python3
"""tools/client-test/lagproxy.py holds each byte back its delay each way, keeps order under jitter, and passes a close on (mp-lag).

    python3 tools/test_lagproxy.py
"""
import asyncio
import os
import socket
import subprocess
import sys
import time
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, 'client-test'))
import lagproxy  # noqa: E402

MP_SH = os.path.join(HERE, 'client-test', 'mp.sh')


def free_port():
    s = socket.socket()
    s.bind(('127.0.0.1', 0))
    port = s.getsockname()[1]
    s.close()
    return port


async def echo(reader, writer):
    while True:
        data = await reader.read(65536)
        if not data:
            break
        writer.write(data)
        await writer.drain()
    writer.close()


async def with_proxy(delay_ms, jitter_ms, body):
    """Runs body(port) against a proxy of delay_ms in front of an echo server."""
    target = await asyncio.start_server(echo, '127.0.0.1', 0)
    target_port = target.sockets[0].getsockname()[1]
    port = free_port()
    ready = asyncio.Event()
    proxy = asyncio.ensure_future(lagproxy.serve(port, target_port, delay_ms, jitter_ms, ready))
    await ready.wait()
    try:
        return await body(port)
    finally:
        proxy.cancel()
        target.close()


async def round_trip(port, payload=b'ping'):
    reader, writer = await asyncio.open_connection('127.0.0.1', port)
    start = time.monotonic()
    writer.write(payload)
    await writer.drain()
    got = b''
    while len(got) < len(payload):
        got += await reader.read(65536)
    elapsed = time.monotonic() - start
    writer.close()
    return got, elapsed


class LagProxyTest(unittest.TestCase):
    def test_delay_each_way(self):
        got, elapsed = asyncio.run(with_proxy(150, 0, round_trip))
        self.assertEqual(b'ping', got)
        # 150 ms there and 150 ms back: a round trip is at least 300 ms, and not much more on a loopback.
        self.assertGreaterEqual(elapsed, 0.29)
        self.assertLess(elapsed, 1.5)

    def test_no_delay_is_quick(self):
        got, elapsed = asyncio.run(with_proxy(0, 0, round_trip))
        self.assertEqual(b'ping', got)
        self.assertLess(elapsed, 0.25)

    def test_jitter_keeps_order(self):
        async def body(port):
            reader, writer = await asyncio.open_connection('127.0.0.1', port)
            sent = b''
            for i in range(40):
                chunk = ('%03d,' % i).encode()
                sent += chunk
                writer.write(chunk)
                await writer.drain()
                await asyncio.sleep(0.002)
            got = b''
            while len(got) < len(sent):
                got += await reader.read(65536)
            writer.close()
            return sent, got
        sent, got = asyncio.run(with_proxy(20, 60, body))
        self.assertEqual(sent, got)

    def test_close_reaches_the_other_side(self):
        async def body(port):
            reader, writer = await asyncio.open_connection('127.0.0.1', port)
            writer.write(b'bye')
            writer.write_eof()
            got = await asyncio.wait_for(reader.read(), 3)
            return got
        self.assertEqual(b'bye', asyncio.run(with_proxy(50, 0, body)))

    def test_bad_arguments(self):
        self.assertEqual(2, lagproxy.main(['lagproxy.py', '1', '2']))
        self.assertEqual(2, lagproxy.main(['lagproxy.py', '1', '2', '-5']))

    def test_mp_sh_lists_lag(self):
        out = subprocess.run(['bash', MP_SH], capture_output=True, text=True).stdout
        self.assertIn('lag MS', out)


if __name__ == '__main__':
    unittest.main()
