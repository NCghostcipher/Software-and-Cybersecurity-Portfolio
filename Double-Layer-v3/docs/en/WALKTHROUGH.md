# Double-Layer-v3 — Walkthrough

[Index](../../README.en.md) | [Italiano](../it/SOLUZIONE.md)

**Organizer-only: contains solution details.**

## Solution
1. From the brief: celestial body → `LUNA`; III-I-IV-II → `(3,1,4,2)`. Encryption applies Vigenère first and transposition second: undo in reverse order.
2. Read the 124 characters excluding the final newline. Split into four 31-character blocks; assign block 1 to column 3, 2 to 1, 3 to 4, 4 to 2.
3. Read each row in order 1,2,3,4 and strip final `~` padding. This recovers the intermediate text.
4. Subtract the repeating LUNA shifts (11,20,13,0) modulo 26 on A–Z only; do not advance the key for spaces, digits or punctuation. Example: C (2) minus L (11) modulo 26 = R (17).
5. Result: `FLAG{LUNA_COLONNE_FACILE}`. This is a fictional challenge value. Verify by running `python solve.py` from the organizer folder. `ORGANIZZATORE_PRIVATO/SOLUZIONE_PASSO_PASSO.md` contains the complete original message.
Keep the solution private while the competition is active.
