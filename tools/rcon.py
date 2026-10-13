#!/usr/bin/env python3
"""Minimal Source RCON client: rcon.py PORT PASSWORD COMMAND..."""
import socket, struct, sys

def pkt(i, t, body):
    b = struct.pack('<ii', i, t) + body.encode() + b'\x00\x00'
    return struct.pack('<i', len(b)) + b

def recv(s):
    n = struct.unpack('<i', s.recv(4))[0]
    data = b''
    while len(data) < n:
        data += s.recv(n - len(data))
    return struct.unpack('<ii', data[:8]), data[8:-2].decode(errors='replace')

port, pw = int(sys.argv[1]), sys.argv[2]
s = socket.create_connection(('127.0.0.1', port), timeout=60)
s.sendall(pkt(1, 3, pw)); (rid, _), _ = recv(s)
if rid == -1: sys.exit('rcon auth failed')
for c in sys.argv[3:]:
    s.sendall(pkt(2, 2, c)); _, out = recv(s); print(f'> {c}\n{out}')
