# BlackVault-v3 — Installation

[Index](../../README.en.md) | [Italiano](../it/INSTALLAZIONE.md)

**Organizer-only: contains solution details.**

## Local setup
Requires Docker and Compose (PHP 8.3/Apache in the image). From the project root, copy `.env.example` to `.env`, set `CTF_SECRET` (at least 32 random characters), `ENTRY_CODE` (at least 16) and `CTF_FLAG` (at least 14, FLAG{...} format). Use lab-only values, never real passwords. Run:
```sh
docker compose up --build
```
Open http://127.0.0.1:8094/. The organizer provides only the invitation code. Use a fresh browser session and DevTools (Network, Headers). Stop with `docker compose down`. Never expose the port or commit `.env`.
Local PHP alternative: export the same variables into the terminal environment, then `php -S 127.0.0.1:8094 -t public public/router.php`. The built-in server is for development only. A 503 indicates missing or undersized configuration.
