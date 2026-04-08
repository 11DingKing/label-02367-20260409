#!/usr/bin/env python3
"""Simple RCON client for Minecraft server testing."""
import socket, struct, sys

def rcon(host, port, password, command):
    sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    sock.settimeout(5)
    sock.connect((host, port))
    
    def send(req_id, ptype, payload):
        data = struct.pack('<ii', req_id, ptype) + payload.encode('utf-8') + b'\x00\x00'
        sock.send(struct.pack('<i', len(data)) + data)
    
    def recv():
        raw = sock.recv(4)
        if len(raw) < 4: return None
        size = struct.unpack('<i', raw)[0]
        data = b''
        while len(data) < size:
            data += sock.recv(size - len(data))
        req_id, ptype = struct.unpack('<ii', data[:8])
        body = data[8:-2].decode('utf-8', errors='replace')
        return req_id, ptype, body
    
    # Login (type 3)
    send(1, 3, password)
    r = recv()
    if r is None or r[0] == -1:
        print("RCON login failed")
        sock.close()
        return None
    
    # Command (type 2)
    send(2, 2, command)
    r = recv()
    sock.close()
    return r[2] if r else None

if __name__ == '__main__':
    cmd = sys.argv[1] if len(sys.argv) > 1 else 'help'
    result = rcon('localhost', 25575, 'money123', cmd)
    if result is not None:
        print(result)
