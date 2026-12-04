# AI-Containment — Testing

[Index](../../README.en.md) | [Italiano](../it/TEST.md)

**Organizer-only: contains solution details.**

## Verification
Python AST syntax checks passed for `app.py` and `tests/test_game.py`. Flask was unavailable in the verification environment, so runtime tests were not run. To reproduce in a virtual environment: `python -m pip install -r requirements.txt pytest`, then from the root `python -m pytest -q`. Tests generate temporary values and cover startup, progression, report access, ordering, invalid codes and reset. The full-solve test uses game constants directly for restoration, so it does not replace a manual walkthrough. Suggested additional test: ensure a fresh session does not inherit progress.
