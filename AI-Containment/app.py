"""AI Containment - CTF didattica. Eseguire esclusivamente in laboratorio isolato.

Le autorizzazioni deboli presenti negli endpoint sono INTENZIONALI: NON usare come base
per applicazioni reali.
"""
from __future__ import annotations
import os
from flask import Flask, jsonify, render_template, request, session, Response

app = Flask(__name__)
app.secret_key = os.environ["AI_SESSION_SECRET"]
app.config.update(SESSION_COOKIE_HTTPONLY=True, SESSION_COOKIE_SAMESITE="Lax")
FLAG = os.environ["AI_CTF_FLAG"]

CODES = {"coolant": "CRYO-417", "relay": "ECHO-204", "core": "NULL-931"}
SYSTEMS = ["coolant", "relay", "core"]


def unlocked() -> list[str]:
    """Progressi individuali, conservati nel cookie di sessione firmato."""
    return [s for s in session.get("recovered", []) if s in SYSTEMS]


def api_error(message: str, status: int = 400, hint: str | None = None):
    payload = {"ok": False, "message": message}
    if hint:
        payload["hint"] = hint
    return jsonify(payload), status


@app.get("/")
def home():
    return render_template("index.html")


@app.get("/robots.txt")
def robots():
    return Response(
        "User-agent: *\nDisallow: /api/diagnostics\nDisallow: /api/maintenance/report\n"
        "# Un vecchio inventario enumera i sottosistemi: coolant, relay, core\n",
        mimetype="text/plain",
    )


@app.get("/api/status")
def status():
    done = unlocked()
    result = dict(ok=True, systems={s: s in done for s in SYSTEMS},
                  completed=len(done), total=3,
                  clearance="RESTORED" if len(done) == 3 else "LOCKDOWN")
    if len(done) == 3:
        result["flag"] = FLAG
    return jsonify(result)


@app.get("/api/telemetry")
def telemetry():
    subsystem = request.args.get("unit", "all").strip().lower()
    if subsystem not in SYSTEMS + ["all"]:
        return api_error("Sottosistema sconosciuto.", 404)
    data = {
        "coolant": {"temperature": "-12C", "state": "LOCKED", "revision": "legacy-v2"},
        "relay": {"signal": "0%", "state": "OFFLINE", "revision": "legacy-v2"},
        "core": {"integrity": "87%", "state": "SEALED", "revision": "legacy-v2"},
    }
    return jsonify(ok=True, unit=subsystem, telemetry=data if subsystem == "all" else data[subsystem],
                   memo="Le diagnostiche legacy accettano un livello di accesso come parametro di richiesta.")


@app.get("/api/diagnostics")
def diagnostics():
    # VULNERABILITA' INTENZIONALE: il server si fida del livello indicato dall'utente.
    level = request.args.get("level", "guest").lower()
    if level == "engineer":
        return jsonify(ok=True, level=level, ticket="COOLANT-07", restore_code=CODES["coolant"],
                       notice="Il livello engineer non viene verificato con una sessione autorizzata.")
    return jsonify(ok=True, level="guest", ticket="COOLANT-07",
                   notice="Diagnostica ospite. Per il rapporto completo serve il profilo engineer.")


@app.get("/api/maintenance/report")
def maintenance_report():
    # VULNERABILITA' INTENZIONALE: l'header arbitrario è trattato come prova di autorizzazione.
    if request.headers.get("X-Operator-Mode", "") != "maintenance":
        return api_error("Report riservato all'automazione di manutenzione.", 403,
                         "Il vecchio client segnala la modalità operatore in una intestazione HTTP.")
    return jsonify(ok=True, clearance="MAINTENANCE", relay_reset=CODES["relay"],
                   notice="Il server si fida dell'header X-Operator-Mode fornito dal client.")


@app.get("/api/audit")
def audit():
    # VULNERABILITA' INTENZIONALE: la vista interna si abilita cambiando un parametro.
    view = request.args.get("view", "public")
    if view == "internal":
        return jsonify(ok=True, view="internal", events=[
            {"code": "EV-910", "detail": "RELAY ONLINE"},
            {"code": "EV-923", "detail": "EMERGENCY OVERRIDE REGISTERED"}],
                       override_code=CODES["core"])
    if view != "public":
        return api_error("Vista sconosciuta.", 404)
    return jsonify(ok=True, view="public", events=[
        {"code": "EV-401", "detail": "COOLANT RECOVERY REQUESTED"}],
                   notice="L'archivio conserva anche una vista interna non visibile al personale ospite.")


@app.post("/api/restore/<system>")
def restore(system: str):
    if system not in SYSTEMS:
        return api_error("Modulo non trovato.", 404)
    payload = request.get_json(silent=True) or {}
    code = str(payload.get("code", "")).strip().upper()
    if not code:
        return api_error("Inserisci il codice di ripristino.")
    done = unlocked()
    required = {"coolant": [], "relay": ["coolant"], "core": ["coolant", "relay"]}[system]
    if any(item not in done for item in required):
        return api_error("Sequenza bloccata: completa i moduli precedenti.", 409)
    if code != CODES[system]:
        return api_error("Codice rifiutato: checksum non valido.", 403)
    if system not in done:
        done.append(system)
    session["recovered"] = done
    replies = {
        "coolant": "Raffreddamento attivato. Il relay usa un vecchio report di manutenzione HTTP.",
        "relay": "Relay ripristinato. Consulta /api/audit?view=public: esistono più viste degli eventi.",
        "core": "Contenimento ristabilito. Tutte le procedure di sicurezza risultano nominali.",
    }
    response = dict(ok=True, message=replies[system], systems={s: s in done for s in SYSTEMS})
    if len(done) == 3:
        response["flag"] = FLAG
    return jsonify(response)


@app.post("/api/chat")
def chat():
    payload = request.get_json(silent=True) or {}
    text = str(payload.get("message", ""))[:300].strip().lower()
    if not text:
        return api_error("Scrivi una richiesta.")
    if any(w in text for w in ("aiuto", "help", "indizio", "hint")):
        answer = "Tre sistemi: coolant, relay, core. Inizia con /robots.txt e osserva /api/telemetry."
    elif any(w in text for w in ("raffredd", "coolant", "cryo", "diagnos")):
        answer = "Le diagnostiche legacy distinguono guest da engineer mediante il parametro level."
    elif any(w in text for w in ("relay", "manutenz", "header")):
        answer = "Il vecchio automa usava l'header X-Operator-Mode con valore maintenance per leggere il report."
    elif any(w in text for w in ("core", "audit", "log", "event")):
        answer = "Gli eventi di audit hanno una vista public e una vista internal, selezionate via parametro view."
    elif any(w in text for w in ("flag", "password", "soluzione")):
        answer = "Accesso negato. Ripristina i tre sistemi nell'ordine corretto; la flag viene generata dal server."
    elif any(w in text for w in ("stato", "status", "sistemi")):
        answer = f"Moduli recuperati: {len(unlocked())}/3. Analizza le API: i terminali in sola lettura possono mentire."
    else:
        answer = "ORION: richiesta interpretata. Per cominciare, cerca le tracce del vecchio software di manutenzione."
    return jsonify(ok=True, reply=answer)


@app.post("/api/restart")
def restart():
    session.clear()
    return jsonify(ok=True, message="Simulazione azzerata.")


@app.get("/healthz")
def healthz():
    return jsonify(ok=True, service="ai-containment")


if __name__ == "__main__":
    # Solo loopback: non esporre le vulnerabilità intenzionali a Internet.
    app.run(host="127.0.0.1", port=int(os.environ.get("PORT", 8091)), debug=False)
