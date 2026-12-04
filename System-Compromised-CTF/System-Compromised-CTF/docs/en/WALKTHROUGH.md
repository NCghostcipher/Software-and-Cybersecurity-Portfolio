# System-Compromised-CTF — Walkthrough

[Index](../../README.en.md) | [Italiano](../it/SOLUZIONE.md)

**Organizer-only: contains solution details.**

## Static solution (no macros)
1. Read Appendix A, check A-03. In Word show hidden text through display options; alternatively open the DOCX as a ZIP and look for `w:vanish` in `word/document.xml`. The run contains `RECOVERY CHANNEL A | TOKEN = NEON`.
2. Read Appendix B. In advanced properties, Summary/Keywords, or in `docProps/core.xml`, find `ripristino=T1JCSVQ=`. It is Base64.
3. Decode with standard Python:
```python
import base64
print(base64.b64decode('T1JCSVQ=').decode('ascii'))
```
This gives `ORBIT`.
4. The organizer confirms NEON and ORBIT. Static inspection of `Challenge.bas` reveals both `StrComp` checks and the final message `FLAG{SYSTEM_COMPROMISED_WORD_AUDIT}`. Running the module is unnecessary. The DOCX alone does not contain the final validation/display procedure.
Tokens and flag are fictional, not service credentials.
