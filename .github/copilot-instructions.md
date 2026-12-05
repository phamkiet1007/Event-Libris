# Copilot instructions for Event-Libris

## Plan-first workflow

- Before making code changes, read `docs/implementation-plan.md` in full.
- Use its progress table and phase checklists to identify the current state,
  prerequisites, and next incomplete work. Continue from that state rather than
  restarting completed work or independently changing the agreed scope.
- If the requested task conflicts with the plan, requires a significant scope
  or design change, or depends on an unresolved decision, stop and ask the user
  before proceeding.
- Preserve existing local work. Inspect the relevant files and current changes
  before editing; do not overwrite unrelated changes.

## Updating the plan

- After completing implementation or verification work, update
  `docs/implementation-plan.md` in the same change set:
  - Mark checklist items complete only when their stated outcomes are verified.
  - Update the phase status and progress table to reflect the actual state.
  - Record concise verification results, blockers, and material decisions in
    the relevant notes or decision log.
  - Leave incomplete, unverified, or blocked items unchecked and describe the
    blocker instead of implying completion.
- Keep the plan aligned with the repository. Do not mark work complete merely
  because it was attempted or because the code compiles.
- If the user asks only for investigation, advice, or a plan, do not modify
  implementation files; update the plan only if the user requests it or the
  investigation materially changes recorded project status.

## Local Docker workflow

Follow the local Docker and phase delivery rules in the root [AGENTS.md](../AGENTS.md).

## Project constraints

- Use the reference repository for architecture and expected behavior, not
  verbatim source copying, unless the user establishes permission or an
  applicable license.
- Keep credentials, tokens, private keys, and real secrets out of tracked files.
- Follow the repository's existing conventions and validate changes with the
  smallest relevant tests/builds; record results and limitations in the plan.
- The phase delivery rule in AGENTS.md authorizes commits and pushes for completed phases.

## Branch, commit, and pull request conventions

- When the user asks to create a branch, use
  `<type>/<short-kebab-case-description>`.
- Allowed branch types: `feat`, `fix`, `docs`, `refactor`, `test`, and `chore`.
- Examples: `feat/borrowing-saga`, `fix/book-projection`,
  `docs/update-setup-guide`.
- Use Conventional Commit messages in the form
  `<type>(<scope>): <imperative summary>`.
- Use the same types as branch names. Keep the scope concise and use the
  relevant service or area, for example
  `feat(bookservice): add book availability query`.
- Write a concise imperative summary. Add a body when context about motivation
  or impact is useful. Use `BREAKING CHANGE: <description>` for breaking
  changes and reference issues in the footer when applicable.
- When the user asks to create a pull request, use this description structure:

  ```markdown
  ## Summary
  - What changed and why

  ## Changes
  - Main implementation details

  ## Verification
  - [ ] Tests/build run: ...
  - [ ] Manual checks: ...

  ## Risks / Notes
  - Compatibility, migration, configuration, or `None`

  ## Checklist
  - [ ] Related `docs/implementation-plan.md` progress updated
  - [ ] No secrets or unrelated generated files included
  ```

- Do not claim tests or checks passed unless they were actually run. Outside
  phase delivery, do not
  create branches, commits, or pull requests unless the user explicitly asks.
