# Double-Layer-v3 — Testing

[Index](../../README.en.md) | [Italiano](../it/TEST.md)

**Organizer-only: contains solution details.**

## Verification performed
`python test.py` completed successfully: ciphertext matches the generator, both ciphers reverse correctly, flag appears only in plaintext, length 124 divisible by 4. All script syntax checked. Repeat from `ORGANIZZATORE_PRIVATO/` with `python test.py`. Suggested further tests: empty text, punctuation, padding and invalid permutations; current code does not validate every permutation or preserve arbitrary trailing `~`.
