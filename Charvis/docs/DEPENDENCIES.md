# Dipendenze incluse

Versioni fissate per questa consegna. I JAR originali sono distribuiti separatamente in Charvis_Librerie.zip: estrarlo nella cartella Charvis per ottenere lib/. SHA-256 in SHA256SUMS.txt. Le librerie native sono dentro i JAR distribuiti dai rispettivi progetti; non sono sostituite con file scaricati al primo avvio.

| File | Provenienza | Licenza principale |
| --- | --- | --- |
| annotations-23.0.0.jar | https://github.com/JetBrains/java-annotations | Apache-2.0 |
| bcprov-jdk18on-1.78.1.jar | https://www.bouncycastle.org/ | Bouncy Castle / MIT |
| flatlaf-3.5.4.jar | https://www.formdev.com/flatlaf/ | Apache-2.0 |
| gson-2.11.0.jar | https://github.com/google/gson | Apache-2.0 |
| kotlin-stdlib-2.1.0.jar | https://github.com/JetBrains/kotlin | Apache-2.0 |
| kotlinx-coroutines-core-jvm-1.10.2.jar | https://github.com/JetBrains/kotlin | Apache-2.0 |
| libsignal-client-0.86.5.jar | https://github.com/signalapp/libsignal | AGPL-3.0 |
| postgresql-42.7.4.jar | https://jdbc.postgresql.org/ | BSD-2-Clause |
| slf4j-api-2.0.16.jar | https://www.slf4j.org/ | MIT |
| slf4j-nop-2.0.16.jar | https://www.slf4j.org/ | MIT |
| sqlite-jdbc-3.46.1.0.jar | https://github.com/xerial/sqlite-jdbc | Apache-2.0 / BSD-2-Clause |
| webrtc-java-0.10.0-linux-x86_64.jar | https://github.com/devopvoid/webrtc-java | Apache-2.0 e avvisi dei componenti nativi |
| webrtc-java-0.10.0-windows-x86_64.jar | https://github.com/devopvoid/webrtc-java | Apache-2.0 e avvisi dei componenti nativi |
| webrtc-java-0.10.0.jar | https://github.com/devopvoid/webrtc-java | Apache-2.0 e avvisi dei componenti nativi |

Le API e il supporto esterno di libsignal possono cambiare; l'integrazione non è un prodotto di Signal e non è supportata dal relativo team. La versione è 0.86.5, non la vecchia libreria Java archiviata 2.8.1. I sorgenti dell'app sono inclusi e distribuiti sotto AGPL-3.0.

Sorgenti delle dipendenze native principali, corrispondenti alle versioni distribuite:
- https://github.com/signalapp/libsignal/tree/v0.86.5
- https://github.com/devopvoid/webrtc-java/tree/v0.10.0
