# Specifications

Product requirements and technical specifications. A spec is written
before work that changes behaviour across several files, or that a
reviewer needs to agree to first. It records what is to be built and how
"done" is checked.

| Spec | Status | What it covers |
|---|---|---|
| [restructure-plan.md](restructure-plan.md) | Agreed ([ADR 0013](../adr/0013-restructure-order-tooling-tests-splits-then-packages.md)); phase 1 not started | the phased order for decomposing the codebase |
| [split-spec.md](split-spec.md) | Agreed; proposals P1 to P6 proposed, pending approval (ADR 0015) | file-by-file detail, execution contexts, PR order |

## Writing a spec

- Name the problem, the constraints (link the ADRs and the hard rules in
  AGENTS.md), what is in and out of scope, and how completion is checked.
- Keep what is agreed apart from what is proposed. A proposal becomes
  agreed through an ADR.
- When the work lands, update the spec's status here. Don't delete it: it
  explains why the code looks the way it does.

There are no product requirement documents for existing features. The
feature list in the [README](../../README.md) is checked against the
strings and code, and serves as the current product description.
