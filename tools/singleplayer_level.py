#!/usr/bin/env python3
"""Patch a server-generated level.dat for singleplayer: cheats on, creative, name. No dependencies."""
import gzip, struct, sys

def rd(b, i, t):
    if t == 1: return struct.unpack_from('>b', b, i)[0], i + 1
    if t == 2: return struct.unpack_from('>h', b, i)[0], i + 2
    if t == 3: return struct.unpack_from('>i', b, i)[0], i + 4
    if t == 4: return struct.unpack_from('>q', b, i)[0], i + 8
    if t == 5: return struct.unpack_from('>f', b, i)[0], i + 4
    if t == 6: return struct.unpack_from('>d', b, i)[0], i + 8
    if t in (7, 11, 12):
        n = struct.unpack_from('>i', b, i)[0]; i += 4
        size = {7: 1, 11: 4, 12: 8}[t]
        return (t, b[i:i + n * size], n), i + n * size
    if t == 8:
        n = struct.unpack_from('>H', b, i)[0]; i += 2
        return b[i:i + n].decode('utf-8'), i + n
    if t == 9:
        et = b[i]; n = struct.unpack_from('>i', b, i + 1)[0]; i += 5
        items = []
        for _ in range(n):
            v, i = rd(b, i, et); items.append(v)
        return ('list', et, items), i
    if t == 10:
        d = []
        while True:
            ct = b[i]; i += 1
            if ct == 0: return d, i
            n = struct.unpack_from('>H', b, i)[0]; i += 2
            name = b[i:i + n].decode('utf-8'); i += n
            v, i = rd(b, i, ct); d.append([ct, name, v])
    raise ValueError(t)

def wr(t, v):
    if t == 1: return struct.pack('>b', v)
    if t == 2: return struct.pack('>h', v)
    if t == 3: return struct.pack('>i', v)
    if t == 4: return struct.pack('>q', v)
    if t == 5: return struct.pack('>f', v)
    if t == 6: return struct.pack('>d', v)
    if t in (7, 11, 12): return struct.pack('>i', v[2]) + v[1]
    if t == 8:
        e = v.encode('utf-8'); return struct.pack('>H', len(e)) + e
    if t == 9:
        _, et, items = v
        return bytes([et]) + struct.pack('>i', len(items)) + b''.join(wr(et, x) for x in items)
    if t == 10:
        out = b''
        for ct, name, cv in v:
            e = name.encode('utf-8')
            out += bytes([ct]) + struct.pack('>H', len(e)) + e + wr(ct, cv)
        return out + b'\x00'
    raise ValueError(t)

def put(d, t, name, v):
    for e in d:
        if e[1] == name:
            e[0], e[2] = t, v; return
    d.append([t, name, v])

path = sys.argv[1]
raw = gzip.decompress(open(path, 'rb').read())
assert raw[0] == 10
n = struct.unpack_from('>H', raw, 1)[0]
root, _ = rd(raw, 3 + n, 10)
data = next(e[2] for e in root if e[1] == 'Data')
put(data, 1, 'allowCommands', 1)
put(data, 3, 'GameType', 1)
put(data, 8, 'LevelName', 'spacexworks_test')
open(path, 'wb').write(gzip.compress(b'\x0a' + struct.pack('>H', n) + raw[3:3 + n] + wr(10, root)))
print('patched', path)
