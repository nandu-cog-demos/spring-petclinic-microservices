# Specs

During the demo run, Devin generates and commits `000-component-map.md` from DeepWiki and the current code. It groups existing Maven modules by responsibility, cites routes, callers and data ownership, and separates existing capabilities from proposed work.

Devin traces the ask's impact radius first, then creates the feature's Spec Kit artifacts under `specs/001-<slug>/`:

1. [`spec.md`](../.specify/templates/spec-template.md) — user outcomes, requirements and acceptance scenarios.
2. [`plan.md`](../.specify/templates/plan-template.md) and `contracts/` — design and interface changes for review.
3. [`tasks.md`](../.specify/templates/tasks-template.md) — approved design split into ordered and parallel implementation tasks.

The map and feature artifacts are generated during the run, not prewritten.
