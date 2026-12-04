"""Esecuzione: pip install -r requirements.txt pytest && pytest -q"""
import pytest
import os, secrets
os.environ.setdefault("AI_SESSION_SECRET", secrets.token_hex(32))
os.environ.setdefault("AI_CTF_FLAG", "FLAG{" + secrets.token_hex(16) + "}")
from app import app, CODES

@pytest.fixture
def client():
    app.config.update(TESTING=True)
    with app.test_client() as client:
        yield client


def test_first_load(client):
    assert client.get('/').status_code == 200
    assert client.get('/healthz').json['ok'] is True
    assert client.get('/api/status').json['completed'] == 0


def test_full_solve(client):
    assert 'engineer' in client.get('/api/diagnostics?level=guest').json['notice']
    assert client.get('/api/maintenance/report').status_code == 403
    assert client.get('/api/maintenance/report', headers={'X-Operator-Mode': 'maintenance'}).json['relay_reset'] == CODES['relay']
    assert client.get('/api/audit?view=internal').json['override_code'] == CODES['core']
    assert client.post('/api/restore/core', json={'code': CODES['core']}).status_code == 409
    for system in ('coolant', 'relay', 'core'):
        response = client.post('/api/restore/'+system, json={'code': CODES[system]})
        assert response.json['ok'] is True
    assert response.json['flag'].startswith('FLAG{')
    assert client.get('/api/status').json['completed'] == 3
    client.post('/api/restart')
    assert client.get('/api/status').json['completed'] == 0


def test_bad_code_does_not_unlock(client):
    assert client.post('/api/restore/coolant', json={'code': 'BAD'}).status_code == 403
    assert client.get('/api/status').json['completed'] == 0
