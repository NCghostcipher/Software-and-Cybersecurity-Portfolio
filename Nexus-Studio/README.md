# Nexus Studio

Italiano | [English](README.en.md)

![Nexus Studio — illustrazione del progetto](media/copertina-nexus-studio.jpg)

**CMS per portfolio bilingue · Sicurezza applicativa · Automazione del deployment**

[Portfolio online](https://nexus-portfolio.ghostcipher.workers.dev/) · [Documentazione tecnica (PDF)](docs/Nexus_Studio_Tecnica_IT.pdf)

## Panoramica

Nexus Studio integra un pannello amministrativo locale, un database cloud e un sistema di pubblicazione automatizzato. Consente di gestire progetti, competenze, certificazioni, curriculum, immagini e testi in italiano e inglese.

## Architettura e flusso di pubblicazione

Il backend Python gestisce autenticazione, accessi e revisioni, mentre l'interfaccia HTML, CSS e JavaScript permette di modificare i contenuti. TiDB Cloud conserva i dati; un esportatore seleziona esclusivamente i contenuti pubblicati e i media associati. Prima del deploy tramite Wrangler su Cloudflare Workers vengono eseguiti Gitleaks e la creazione di un archivio di release verificato; dopo il deploy vengono confrontati i byte di HTML e JSON e controllata la presenza di sei intestazioni di sicurezza tramite HTTPS.

Il sito pubblico distribuisce soltanto risorse statiche, senza pannello amministrativo o connessione diretta al database. La pubblicazione delle bozze e il deploy online sono operazioni distinte.

```mermaid
flowchart LR
    A[Studio locale] --> B[Database SQL cloud]
    B --> C[Contenuti pubblicati]
    C --> D[Esportazione statica]
    D --> E[Scansione e backup]
    E --> F[Risorse statiche Cloudflare]
    F --> G[Verifica online]
```

## Funzionalità principali

- Gestione bilingue dei contenuti, bozze e cronologia delle revisioni
- Gestione separata di progetti, competenze, immagini, curriculum e attestati
- Autenticazione locale e separazione dei privilegi per le operazioni sul database
- Esportazione statica dei soli contenuti pubblici e backup automatico delle release
- Scansione Gitleaks prima del deploy e verifica di integrità tramite HTTPS dopo il deploy
- Interfaccia pubblica e pannello amministrativo responsive

## Tecnologie

Python, JavaScript, HTML5, CSS3, SQL, TiDB Cloud, Cloudflare Workers, Wrangler, Gitleaks, PowerShell, Git.

## Interfaccia

Le schermate mostrano il frontend effettivo con dati dimostrativi fittizi e backend simulato, non l'ambiente di produzione. Non sono presenti account di produzione o dati privati.

![Panoramica di Studio, demo](media/studio-panoramica-demo.png)

![Editor bilingue dei progetti, demo](media/studio-editor-demo.png)

## Sicurezza e verifica

Durante il collaudo dal PC locale è stata confermata una pubblicazione riuscita, con hash coincidenti per HTML e JSON e le intestazioni di sicurezza previste. Non si tratta di un penetration test indipendente né di una garanzia di sicurezza. La verifica automatica non confronta ogni file multimediale. Gli archivi delle release non sostituiscono i backup privati e del database. Il rollback non è automatico.

## Ambito del repository

Questa cartella contiene solo documentazione pubblica e immagini dimostrative. Il codice amministrativo privato, le configurazioni del database, le credenziali, i media privati e i backup non sono inclusi. Il collegamento al sito online conduce al portfolio pubblico, non al pannello amministrativo.

**Progetto:** Nicolò Carotenuto (NCghostcipher) · Dicembre 2026
