"""The socket edges the Mission Control tests share (mission-test-hygiene, 2026-12-04): start a server on a free port and wait until it
answers, stop it and check that its socket is closed and its thread ended, send raw bytes and read to the close, and a listening socket for a fake peer.
Not a test and not part of the dashboard: tools/test_mission_server.py, tools/test_mission_timeline.py and tools/test_mission_look.py import it.
"""
import socket
import threading
import time

HOST = "127.0.0.1"


def connect(port, timeout=10):
    return socket.create_connection((HOST, port), timeout=timeout)


def listening(port):
    """True while something accepts a connection on the port."""
    try:
        connect(port, timeout=2).close()
    except OSError:
        return False
    return True


def wait_listening(port, seconds=10):
    """Waits until the port accepts a connection; False if it never did."""
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if listening(port):
            return True
        time.sleep(0.02)
    return False


def start(test, httpd):
    """Serves the http.server object in a daemon thread, waits until its port answers, and closes it when the test ends.
    Returns the thread; the port is httpd.server_address[1]."""
    thread = threading.Thread(target=httpd.serve_forever, daemon=True)
    thread.start()
    test.assertTrue(wait_listening(httpd.server_address[1]), "the server did not start answering")
    test.addCleanup(stop, test, httpd, thread)
    return thread


def stop(test, httpd, thread=None):
    """Shuts the server down and checks that it let go: its own listening socket is closed and its serving thread has ended. The server's
    objects are checked, not the port number: once the socket is closed another job on this machine may take the same free port at once,
    and a connect to it would then blame a server that did close (mission-r2-nits)."""
    httpd.shutdown()
    httpd.server_close()
    if thread is not None:
        thread.join(5)
        test.assertFalse(thread.is_alive(), "the server's thread still runs after the server was shut down")
    test.assertEqual(httpd.socket.fileno(), -1, "the server's socket is still open after the server was closed")


def exchange(port, request):
    """Sends the raw bytes and reads until the other end closes; returns everything received."""
    with connect(port) as raw:
        raw.sendall(request)
        data = b""
        while True:
            chunk = raw.recv(65536)
            if not chunk:
                return data
            data += chunk


def listener(test):
    """A socket listening on a free port, closed when the test ends: (socket, port), for a fake peer."""
    sock = socket.socket()
    sock.bind((HOST, 0))
    sock.listen(1)
    test.addCleanup(sock.close)
    return sock, sock.getsockname()[1]
