# Nexus Studio

![Nexus Studio — project illustration](media/copertina-nexus-studio.jpg)

**Bilingual portfolio CMS · Application security · Deployment automation**

[Live portfolio](https://nexus-portfolio.ghostcipher.workers.dev/) · [Technical documentation (EN)](docs/Nexus_Studio_Technical_EN.pdf) · [Documentazione tecnica (IT)](docs/Nexus_Studio_Tecnica_IT.pdf)

## English

Nexus Studio combines a local administration panel, a cloud database and an automated publishing system. It manages projects, skills, certifications, CVs, images and content in Italian and English.

### Architecture and workflow

The private administration environment is separated from the static public website. A cloud SQL database stores content and revisions. The release exporter selects published content and referenced media only. Gitleaks scanning and a verified release archive precede Cloudflare deployment; the verifier then checks exact HTML and JSON bytes and the presence of six security headers over HTTPS.

```mermaid
flowchart LR
    A[Local Studio] --> B[Cloud SQL database]
    B --> C[Published snapshot]
    C --> D[Static export]
    D --> E[Secret scan and backup]
    E --> F[Cloudflare static assets]
    F --> G[Online verification]
```

### Main features

- Bilingual content management, drafts and revision history
- Separate management of projects, skills, images, CVs and certificates
- Local authentication and role separation for database operations
- Public-only static export and automated release backup
- Gitleaks gate before deployment; HTTPS integrity verification after deployment
- Responsive public UI and administration interface

### Technologies

Python, JavaScript, HTML5, CSS3, SQL, TiDB Cloud, Cloudflare Workers, Wrangler, Gitleaks, PowerShell, Git.

## Italiano

Nexus Studio integra un pannello amministrativo locale, un database cloud e un sistema di pubblicazione automatizzato. Consente di gestire progetti, competenze, certificazioni, curriculum, immagini e testi in italiano e inglese.

Il backend Python gestisce autenticazione, accessi e revisioni, mentre l’interfaccia HTML, CSS e JavaScript permette di modificare i contenuti. TiDB Cloud conserva i dati; un esportatore genera una release statica da pubblicare tramite Wrangler su Cloudflare Workers. Prima del deploy vengono eseguiti Gitleaks e il backup del pacchetto; dopo il deploy vengono verificati HTML, JSON e intestazioni di sicurezza.

Il sito pubblico distribuisce soltanto risorse statiche, senza pannello amministrativo o connessione diretta al database. La pubblicazione delle bozze e il deploy online sono operazioni distinte.

### Interfaccia / Interface

The following screenshots show the actual Studio frontend using synthetic demonstration records and a simulated backend. No production accounts or private data are displayed.

Le schermate mostrano il frontend effettivo con dati dimostrativi fittizi e backend simulato, non l'ambiente di produzione.

![Studio dashboard, demo](media/studio-panoramica-demo.png)

![Bilingual project editor, demo](media/studio-editor-demo.png)

### Security and verification / Sicurezza e verifica

The owner reported a successful deployment with matching HTML and JSON hashes and the required security headers. This is not an independent penetration test or a guarantee of security. The post-deploy check does not verify every media asset. Release archives do not replace database and private-document backups. No automatic rollback is implemented.

Il proprietario ha confermato una pubblicazione riuscita, hash coincidenti per HTML e JSON e le intestazioni di sicurezza previste. Non è un penetration test indipendente né una garanzia di sicurezza. La verifica automatica non confronta ogni file multimediale. Gli archivi delle release non sostituiscono i backup privati e del database. Il rollback non è automatico.

## Repository scope / Ambito del repository

This folder contains public project documentation and demonstration images only. The private administrative source code, database configuration, credentials, private media and backups are intentionally excluded. The live link leads to the public portfolio, not the administrative panel.

Questa cartella contiene solo documentazione pubblica e immagini dimostrative. Il codice amministrativo privato, le configurazioni del database, le credenziali, i media privati e i backup non sono inclusi.

**Project / Progetto:** Nicolò Carotenuto (NCghostcipher) · December 2026
