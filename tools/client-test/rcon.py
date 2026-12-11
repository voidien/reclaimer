"""Sends one command to a Minecraft server over RCON and prints the reply (tools/client-test/mp.sh, the multiplayer checks).

    python3 -I tools/client-test/rcon.py PORT PASSWORD "command"

Exit 0 with the reply printed, 1 when the server cannot be reached or refuses the password.
"""
import socket
import struct
import sys

AUTH, COMMAND = 3, 2


def packet(request_id, kind, text):
    """One RCON packet: its length, then the id, the kind, the text and two zero bytes, little-endian."""
    body = struct.pack('<ii', request_id, kind) + text.encode('utf-8') + b'\x00\x00'
    return struct.pack('<i', len(body)) + body


def read(sock):
    """One reply: (id, kind, text)."""
    head = recv_exactly(sock, 4)
    length = struct.unpack('<i', head)[0]
    body = recv_exactly(sock, length)
    request_id, kind = struct.unpack('<ii', body[:8])
    return request_id, kind, body[8:-2].decode('utf-8', 'replace')


def recv_exactly(sock, n):
    data = b''
    while len(data) < n:
        part = sock.recv(n - len(data))
        if not part:
            raise ConnectionError('the server closed the connection')
        data += part
    return data


def run(port, password, command):
    with socket.create_connection(('127.0.0.1', port), timeout=10) as sock:
        sock.sendall(packet(1, AUTH, password))
        request_id, _, _ = read(sock)
        if request_id == -1:
            raise PermissionError('the server refused the RCON password')
        sock.sendall(packet(2, COMMAND, command))
        return read(sock)[2]


if __name__ == '__main__':
    if len(sys.argv) != 4:
        print(__doc__.strip(), file=sys.stderr)
        sys.exit(2)
    try:
        print(run(int(sys.argv[1]), sys.argv[2], sys.argv[3].lstrip('/')))
    except (OSError, PermissionError) as e:
        print(f'rcon: {e}', file=sys.stderr)
        sys.exit(1)
