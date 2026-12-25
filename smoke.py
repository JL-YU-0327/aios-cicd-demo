"""Run against an isolated test DB. Leaves one demo ticket in the DB."""
import json, os, subprocess, time, urllib.request, urllib.error
from uuid import uuid4

import socket
from pathlib import Path
java = 'java'
if os.environ.get('JAVA_HOME'):
    java = str(Path(os.environ['JAVA_HOME']) / 'bin' / ('java.exe' if os.name == 'nt' else 'java'))
def call(path, code=200, body=None):
    req = urllib.request.Request(base+path, None if body is None else json.dumps(body).encode(),
                                 {'Content-Type':'application/json'})
    try:
        response = urllib.request.urlopen(req, timeout=5)
    except urllib.error.HTTPError as e:
        response = e
    with response:
        data = response.read()
        assert response.status == code, (path, response.status, data[:200])
        return json.loads(data) if path.startswith(('/api','/health')) else data

name = '测试-' + uuid4().hex
for attempt in range(2):
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    base = f'http://127.0.0.1:{port}'
    with open('target/smoke.log','ab') as log:
        p = subprocess.Popen([java,'-jar','target/tickets.jar','--server.address=127.0.0.1',f'--server.port={port}'],
            stdout=log, stderr=log, env=dict(os.environ, AIOS_ENV='test', FAIL_HEALTH='0'))
        try:
            for _ in range(90):
                if p.poll() is not None:
                    raise RuntimeError('See target/smoke.log')
                try:
                    assert call('/health')['env']=='test'
                    break
                except urllib.error.URLError:
                    time.sleep(.5)
            else:
                raise TimeoutError()
            if attempt == 0:
                assert b'app.js' in call('/') and b'api' in call('/app.js')
                print(call('/api/version'))
                call('/api/tickets',400,{'title':' ','priority':'P1'})
                ticket = call('/api/tickets',201,{'title':name,'priority':'P1'})['id']
                path = f'/api/tickets/{ticket}/advance/'
                call(path+'0',200,{})
                call(path+'0',409,{})
                call(path+'1',200,{})
                call(path+'2',409,{})
                assert call('/api/simulate',500)['trace_id']
                call('/health')
            else:
                assert any(t['title']==name and t['stage']==2 for t in call('/api/tickets')['items'])
        finally:
            p.terminate()
            p.wait()
print('PASS: HTTP, transitions, conflict, error, restart and PostgreSQL persistence')
