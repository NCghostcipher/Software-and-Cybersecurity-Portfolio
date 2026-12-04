# Riferimenti tecnici primari

- JSSE/TLS Java 21: https://docs.oracle.com/en/java/javase/21/security/java-secure-socket-extension-jsse-reference-guide.html
- Swing e EDT: https://docs.oracle.com/javase/tutorial/uiswing/concurrency/dispatch.html
- Progetti Java con Ant in NetBeans: https://netbeans.apache.org/tutorial/main/kb/docs/java/javase-intro/
- FlatLaf: https://www.formdev.com/flatlaf/
- libsignal attuale: https://github.com/signalapp/libsignal
- API della versione inclusa: sorgenti org.signal:libsignal-client:0.86.5, Maven Central.
- WebRTC per Java: https://github.com/devopvoid/webrtc-java
- API della versione inclusa: sorgenti dev.onvoid.webrtc:webrtc-java:0.10.0, Maven Central.
- Argon2 password storage: https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html
- TOTP: https://www.rfc-editor.org/rfc/rfc6238.html

Il progetto usa webrtc-java in luogo di libjitsi/ice4j: è una scelta implementativa di un motore nativo Java per ICE e DTLS-SRTP, non una riproduzione del motore multimediale nel canale dei messaggi.

## Accessibilità e comunicazione web

- [WCAG 2.1, raccomandazione W3C](https://www.w3.org/TR/WCAG21/)
- [W3C WAI, valutazione dell’accessibilità](https://www.w3.org/WAI/test-evaluate/)
- [WebSocket, RFC 6455](https://www.rfc-editor.org/rfc/rfc6455)
- [TURN, RFC 8656](https://www.rfc-editor.org/rfc/rfc8656)
