# PetClinic SDD Constitution

1. **Evidence first.** Use DeepWiki to discover components; verify the affected paths and contracts in source.
2. **Design before code.** Write one feature spec and implementation plan. Identify direct changes, downstream effects, read-only dependencies and untouched modules. Implement only after explicit approval.
3. **Small, tested changes.** Keep one focused PR per task, run its module tests, and provide evidence for any changed user flow. Never merge demo PRs.
