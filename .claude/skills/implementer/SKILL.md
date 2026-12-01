---
name: implementer
description: Implement a task from a plan (a Markdown file or a Lavish HTML doc), then run style, correctness and plan/RFC reviewers and triage their findings without scope creep. Use when the user says "implement this plan", "implement <file>", or invokes /implementer with a plan path.
---

# Implementer

Implements a plan, has it reviewed, and applies only the findings that are
worth it. Decisions that are the user's go to them as a Lavish question page,
never as a guess.

## Input

The argument is the plan: a `.md` file, or a Lavish doc under `.lavish/`
(`.html`). If none is given, ask which plan to use.

## 1. Load the rules and the plan

Read all of these before writing any code:

- `.claude/code-style.md` (local, gitignored): the main style checklist.
- `AGENTS.md`: the repository rules, including shared branches, comments,
  visibility, tests and writing for people.
- The plan, in full. For a Lavish doc, read the HTML and treat answered
  questions, decision tables and comments on it as part of the plan. If a
  Lavish session for it is open, run `npx -y lavish-axi poll <file>` once to
  collect feedback that is still queued.
- Any RFC or design doc the plan links (usually under `docs/`). The RFC
  defines required behaviour; the plan defines how this task meets it.

## 2. Settle open decisions first

List the decisions the plan leaves open. Resolve one yourself only when the
plan, the RFC, the code or an established convention makes the answer
evident. For every other one, ask the user before implementing it (see
[Asking the user](#asking-the-user)). Implement the parts that do not depend
on the answer while you wait.

## 3. Implement

- Work on the branch the plan names, or create one off the plan's base.
  Check branches out in the main checkout; do not create worktrees.
- Make one commit per logical step, each titled as a conventional commit.
- Keep to the plan's scope. Do not improve adjacent code.
- Every behaviour gets a test that says why it matters. Check that each new
  test fails when the logic it guards is broken (a quick mutation, then
  revert).
- Before review, go through every new or changed function and check it
  against "The checks every function must pass" in `.claude/code-style.md`:
  its name says what it does, it does one job, and its module exposes nothing
  it does not have to. Fix what fails before launching the reviewers.
- Run the checks that apply: the `rust-checks` skill for Rust, codegen when
  the trait surface changes, and the native compile gates when bindings
  change. Update README, AGENTS.md and any other docs this change affects.

## 4. Review

When the implementation is done and its checks pass, launch three read-only
review agents in parallel, all in one message. Give each the diff range
(`git diff <base>..HEAD`), the plan path and the RFC path, and tell it not to
edit, commit or check out anything.

1. **Style**: reads `.claude/code-style.md` in full first, then checks the
   diff against it, AGENTS.md and the user's global rules. It must list every
   new or changed function and, for each, report whether it passes "The
   checks every function must pass": the name says what it does without the
   body, it does one job (validating, deriving, computing or mutating, not
   two), and every new `pub` item or re-export is needed by another layer. It
   also flags tests moved out of their module and redundant tests. It
   measures function lengths and indentation rather than guessing.
2. **Correctness**: looks for bugs. Each finding needs a concrete failure
   scenario: the inputs or state, and the wrong result.
3. **Plan and RFC alignment**: checks that every requirement in the plan and
   the RFC is met, and that the code does nothing either of them rules out.
   It cites the requirement for each finding. It also flags every new trait,
   struct field or constructor dependency the plan's types do not list, and
   every change to an existing type the plan does not declare. Each such
   difference is either brought in line with the plan or brought to the
   user, never kept without a word.

Ask each reviewer to rank its findings, mark each one MUST or NIT, and keep
its report short.

## 5. Triage the findings

Verify every finding against the code before acting on it. Reviewers are
sometimes wrong.

Give each verified finding one of these dispositions:

- **Fix**: a real rule violation, a bug with impact, or a missed requirement,
  where the fix stays within the plan's scope.
- **Defer**: a real issue that is not worth fixing now. Defer when most of
  these hold:
  - the impact is low;
  - it is rare, such as a one-in-a-million race or an input no caller sends;
  - the fix is large or risky, or reaches outside the plan's scope.

  Record each deferral as a known limit (in the PR description, or in the
  plan if no PR exists), with one sentence on why.
- **Reject**: the reviewer is wrong. Say why in one line.
- **Ask**: you cannot tell which of these applies, or the fix needs a design
  decision. Go to [Asking the user](#asking-the-user).

Do not let a review grow the task: new features, unrelated refactors and
"while we're here" changes are deferred or asked about, never just done.
After applying fixes, rerun the checks. Do not start another full review
round; if a fix was large, have one reviewer check that fix alone.

## 6. Report

Tell the user:

- What was implemented, with the commits.
- Every finding and its disposition, grouped as fixed, deferred (with
  reasons), rejected (with reasons) and waiting on the user.
- Which checks ran and their results, and anything not verified.

Do not push or open a pull request unless asked. When asked, push to the
review mirror first.

## Asking the user

Ask through a Lavish page, never by guessing. Load the `lavish` skill and its
`input` playbook (and `code` when showing code), then:

1. Write `.lavish/<topic>-questions.html`. Reuse the styles of the existing
   `.lavish/` docs so the pages look alike.
2. For each question, give enough context to decide without opening the code:
   - what the problem is and why it matters, with the effect on users;
   - the evidence, as rendered code excerpts with `file:line` labels, or a
     diagram when the issue is a flow;
   - two to four options with their trade-offs, the recommended one first and
     labelled as recommended;
   - a form with one radio group, an optional note and a "Queue answer"
     button that queues exactly one prompt.
3. Put batches of small yes/no items, such as review fixes, in one checklist
   form with stable IDs, all checked by default.
4. Open it with `npx -y lavish-axi <file>` and run
   `npx -y lavish-axi poll <file>` as a background task. Tell the user the
   page's URL and what it asks.
5. Apply the answers, account for every queued ID, and reply on the page with
   `npx -y lavish-axi reply <file> --agent-reply-file <summary.md>`.
