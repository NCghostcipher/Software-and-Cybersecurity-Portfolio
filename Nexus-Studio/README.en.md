# Nexus Studio

[Italiano](README.md) | English

![Nexus Studio — project illustration](media/copertina-nexus-studio.jpg)

**Bilingual portfolio CMS · Application security · Deployment automation**

[Live portfolio](https://nexus-portfolio.ghostcipher.workers.dev/) · [Technical documentation (PDF)](docs/Nexus_Studio_Technical_EN.pdf)

## Overview

Nexus Studio combines a local administration panel, a cloud database and an automated publishing system. It manages projects, skills, certifications, CVs, images and content in Italian and English.

## Architecture and workflow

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

## Main features

- Bilingual content management, drafts and revision history
- Separate management of projects, skills, images, CVs and certificates
- Local authentication and role separation for database operations
- Public-only static export and automated release backup
- Gitleaks gate before deployment; HTTPS integrity verification after deployment
- Responsive public UI and administration interface

## Technologies

Python, JavaScript, HTML5, CSS3, SQL, TiDB Cloud, Cloudflare Workers, Wrangler, Gitleaks, PowerShell, Git.

## Interface

The following screenshots show the actual Studio frontend using synthetic demonstration records and a simulated backend. No production accounts or private data are displayed.

![Studio dashboard, demo](media/studio-panoramica-demo.png)

![Bilingual project editor, demo](media/studio-editor-demo.png)

## Security and verification

A successful deployment with matching HTML and JSON hashes and the required security headers was confirmed during local testing against the live website. This is not an independent penetration test or a guarantee of security. The post-deploy check does not verify every media asset. Release archives do not replace database and private-document backups. No automatic rollback is implemented.

## Repository scope

This folder contains public project documentation and demonstration images only. The private administrative source code, database configuration, credentials, private media and backups are intentionally excluded. The live link leads to the public portfolio, not the administrative panel.

**Project:** Nicolò Carotenuto (NCghostcipher) · December 2026
