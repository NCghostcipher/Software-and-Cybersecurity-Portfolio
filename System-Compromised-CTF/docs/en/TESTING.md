# System-Compromised-CTF — Testing

[Index](../../README.en.md) | [Italiano](../it/TEST.md)

**Organizer-only: contains solution details.**

## Verification
ZIP/XML inspected: `w:vanish` contains NEON, keywords contains `T1JCSVQ=`; no VBA parts exist in the DOCX. `Challenge.bas` statically reviewed: both comparisons and final message agree. Word and VBA were not run. To repeat without macros, open the file as a ZIP and verify the XML parts. For optional organizer functional testing in a prepared environment, check wrong input is rejected, cancel exits, correct tokens return the final message. Do not claim an unexecuted runtime test passed.
