# BlackVault-v3 — Testing

[Index](../../README.en.md) | [Italiano](../it/TEST.md)

**Organizer-only: contains solution details.**

## Checks performed
PHP lint passed for `public/index.php`, `public/router.php`, `private/engine.php`. Local HTTP test using built-in PHP: 15 assertions passed, covering initial denial, invitation, robots, failed and successful login, audit header, reconciliation, search, record 864 denied before 341, successful export and logout. Temporary environment values were generated and not archived. Docker/Apache, graphical browser and deployment were not tested.
## Manual reproduction
Follow the walkthrough in a fresh session; verify export is unavailable before completion. Repeat with an incorrect invitation and try search before audit. Check export is unavailable after logout. These checks are not a full penetration test.
