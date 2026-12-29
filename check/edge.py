"""A browser that really draws, without a window: for checks that depend on frames. Only for pages on this computer."""
import base64
import json
import os
import secrets
import shutil
import socket
import struct
import subprocess
import tempfile
import threading
import time
import urllib.request

EDGE = os.environ.get('EDGE') or r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'


class Browser:
    """One browser for many pages, each in a window of its own: starting it takes longer than a whole check."""
    def __init__(self):
        self.dir = tempfile.mkdtemp(prefix='edge-check-')
        self.p = subprocess.Popen([EDGE, '--headless=new', '--remote-debugging-port=0', '--user-data-dir=' + self.dir, '--no-first-run', '--mute-audio', '--disable-renderer-backgrounding', '--disable-backgrounding-occluded-windows', 'about:blank'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        f = os.path.join(self.dir, 'DevToolsActivePort')
        for _ in range(150):
            if os.path.exists(f) and len(open(f).read().split()) == 2:
                break
            time.sleep(.1)
        port, path = open(f).read().split(); self.port = int(port); self.lock = threading.Lock(); self.main = Edge(self, path)

    def page(self, url, width=412, height=915, scale=1.5, dark=False):
        assert url.startswith('http://127.0.0.1:')
        with self.lock:                                        # one connection, asked by several checks
            target = self.main.do('Target.createTarget', url='about:blank', newWindow=True, width=width, height=height)['targetId']
        e = Edge(self, '/devtools/page/' + target)
        for x in ('Page', 'Runtime'):
            e.do(x + '.enable')
        e.do('Emulation.setDeviceMetricsOverride', width=width, height=height, deviceScaleFactor=scale, mobile=True)
        e.do('Emulation.setTouchEmulationEnabled', enabled=True)
        e.do('Emulation.setEmulatedMedia', features=[{'name': 'prefers-color-scheme', 'value': 'dark' if dark else 'light'}])
        e.do('Page.navigate', url=url)
        for _ in range(400):                                   # until the page and all its scripts are there
            if e.do('Runtime.evaluate', expression="document.readyState === 'complete' && (typeof S === 'object' || !document.scripts.length)", returnByValue=True)['result'].get('value') and e.do('Runtime.evaluate', expression='location.href', returnByValue=True)['result'].get('value') != 'about:blank':
                break
            time.sleep(.05)
        return e

    def close(self):
        try:
            self.main.do('Browser.close')
        except Exception:
            pass
        try:
            self.p.wait(8)
        except subprocess.TimeoutExpired:
            self.p.kill()
        time.sleep(.5)
        shutil.rmtree(self.dir, ignore_errors=True)


class Edge:
    def __init__(self, browser, path):
        port = browser.port; self.s = socket.create_connection(('127.0.0.1', port), timeout=25)
        self.s.sendall(f'GET {path} HTTP/1.1\r\nHost: 127.0.0.1:{port}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: {base64.b64encode(secrets.token_bytes(16)).decode()}\r\nSec-WebSocket-Version: 13\r\n\r\n'.encode())
        self.f, self.n, self.errors = self.s.makefile('rb'), 0, []
        while self.f.readline().strip():
            pass

    def _read(self):
        data = b''
        while True:
            a, b = self.f.read(2)
            n = b & 127
            n = struct.unpack('>H', self.f.read(2))[0] if n == 126 else struct.unpack('>Q', self.f.read(8))[0] if n == 127 else n
            data += self.f.read(n)
            if a & 128:
                return json.loads(data)

    def do(self, method, **params):
        self.n += 1
        raw, mask = json.dumps({'id': self.n, 'method': method, 'params': params}).encode(), secrets.token_bytes(4)
        head = bytes([129]) + (bytes([128 | len(raw)]) if len(raw) < 126 else bytes([254]) + struct.pack('>H', len(raw)) if len(raw) < 65536 else bytes([255]) + struct.pack('>Q', len(raw)))
        self.s.sendall(head + mask + bytes(c ^ mask[i % 4] for i, c in enumerate(raw)))
        while True:
            m = self._read()
            if m.get('method') == 'Runtime.exceptionThrown':
                d = m['params']['exceptionDetails']
                self.errors.append((d.get('exception', {}).get('description') or d['text'])[:400])
            if m.get('id') == self.n:
                if 'error' in m:
                    raise RuntimeError(m['error'])
                return m['result']

    def js(self, code):
        r = self.do('Runtime.evaluate', expression='(async () => {' + code + '})()', awaitPromise=True, returnByValue=True)
        if 'exceptionDetails' in r:
            raise RuntimeError(r['exceptionDetails'].get('exception', {}).get('description') or r['exceptionDetails']['text'])
        return r['result'].get('value')

    def shot(self, path):
        with open(path, 'wb') as f:
            f.write(base64.b64decode(self.do('Page.captureScreenshot', format='png')['data']))

    def close(self):
        try:
            self.do('Page.close')
        except Exception:
            pass
        self.s.close()
