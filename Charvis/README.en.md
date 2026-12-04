# Charvis

[Italiano](README.md) | English

## Overview
Java Swing desktop application for LAN communication. An integrated TLS server manages accounts, contacts, chats and groups, attachments, statuses, social features, polls and games using virtual coins only. Audio/video and screen-sharing components are included; the smartphone gateway is documented separately.

## Requirements
- 64-bit JDK 21, Apache Ant or NetBeans; Windows/Linux x86-64.
- Separate `Charvis_Librerie.zip`: extract into the `Charvis` directory so JAR files are in `lib/`. Keep large binaries out of the repository and comply with dependency licenses.

## Installation and startup
1. Extract the ZIP and open `Charvis` in a terminal. Restore the libraries as described above.
2. Build and launch:
   ```sh
   ant clean jar
   java -jar dist/Charvis.jar
   ```
   Alternatively open the project in NetBeans and press F6.
3. On the host PC select **Avvia il server** (Start server), choose a port (e.g. 7443) and start it. The next port handles transfers. Keep the host panel open.
4. Select **Accedi su questo PC** (Sign in on this PC), register a new account and keep its recovery code private.
5. Launch a second client, select **Connettiti** (Connect), enter the host LAN IP/port or invitation and verify the TLS fingerprint. Register a separate test account. Allow the ports on private networks only if required.
6. Add the accounts as contacts, accept the request and exchange messages. Optional demo accounts are created on demand; passwords are generated at runtime or set through the local `CHARVIS_DEMO_PASSWORD` environment variable. Use a disposable database.

## How it works
`src/cyberchat/launcher/` handles startup; `client/` contains the UI and services; `server/` contains server logic; `sql/` contains the SQLite schema; `web/` contains the gateway. Events travel over sockets with concurrent connection handling. See `docs/SMARTPHONE.md`, `docs/ARCHITETTURA_CHARVIS.md` and the original guide for details.

## Verification and limitations
`ant test ui-test` runs the provided tests. Compilation was checked during the previous review; GUI, media, cryptographic integration and complete runtime behavior were not retested. Do not expose the server or local data publicly. Keep accounts, keys and databases out of the repository.

Previous guide (historical reference; follow this guide if instructions differ): [README.original.md](README.original.md).
