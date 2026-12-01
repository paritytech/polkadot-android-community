---
name: architect
description: Turns a rough task description, notes and ideas into an approved, de-risked implementation plan (a Lavish HTML doc), then hands it to the implementer skill. Investigates every major unknown, closes every scope gap with the user through Lavish question pages, and shows the architecture as per-layer code the user reviews before any implementation. Use when the user says "architect this", "plan this task", or invokes /architect with a task description.
---

# Architect

The first stage before `implementer`. It turns the user's description, which
may be rough and incomplete, into a plan the implementer can execute in one
go, asking the user at most about minor details. All major work happens
here: finding the unknowns, resolving them, and making the scope clear.

The architect writes no production code, only throwaway probes (see
[Investigate](#3-investigate-and-de-risk)).

## 1. Load the context

Read before investigating anything:

- `.claude/code-style.md` (local, gitignored) and `AGENTS.md`. The plan must
  already respect them, so the implementer does not have to redesign.
- Every RFC, issue, design doc or earlier plan the description links or
  names. Check `.lavish/` for earlier plans and handoff notes on the same
  topic (`*-plan.html`, `*-handoff.md`).
- The current branch and recent commits, to know what the task builds on.

## 2. List the unknowns

Write a working list (not shown to the user yet) with three kinds of item:

| Kind | Example | Resolved by |
| --- | --- | --- |
| **Gap** | "Should a failed sync retry?" The description does not say. | The user |
| **Risk** | "Can subxt decode this pallet's storage offline?" Nobody knows yet. | Investigation |
| **Decision** | "One trait or two?" Several designs work. | Investigation, then the user if not evident |

A good test for each part of the task: could the implementer start on it
right now without asking anything or reading code to find out how things
work? If not, there is an unknown.

## 3. Investigate and de-risk

Resolve every risk and as many decisions as the evidence allows.

- Find every module the task touches and the patterns it should follow. Ask
  exploration subagents for conclusions with `file:line` evidence, not dumps.
- Design every layer the task touches against the
  [architecture checklist](#architecture-checklist). For each layer, list
  the existing traits, structs and test doubles that already do part of the
  job. A new type is the last resort: first reuse an existing one, then
  extend it.
- Check external facts rather than assuming them: library APIs and versions
  in `Cargo.lock`, chain metadata, platform behaviour on iOS, Android and WASM.
- When reading cannot settle a question (performance, whether an API
  composes, whether a type fits UniFFI), write a small probe in the
  scratchpad directory and run it. Probes are never committed. Record what
  the probe showed in the plan.
- A decision is evident only when the RFC, the code or an established
  convention in this repo settles it. Otherwise it goes to the user.

A risk is resolved when the plan states the answer and the evidence for it.
"We will figure it out during implementation" is not resolved.

### Architecture checklist

- Each type has one layer's concern. A chain query and decryption do not
  share a type.
- A type receives its dependencies; it does not build them.
- A trait has a stated reason when it has one production implementor.
  Generic parameters and associated types (such as a generic error type)
  exist only when a caller needs them.
- No new abstraction sits next to an existing one that does the same job,
  test doubles included.
- An existing type that does not fit as it is (it fetches more than needed,
  or is rebuilt on every call) gets a declared change in the plan.
- State lives in the component that owns it. No separate component mirrors
  it.

## 4. Ask the user

Ask about every gap and every decision that is not evident, before writing
the plan and again whenever investigation raises a new question. Batch the
questions into one Lavish page per round. Load the `lavish` skill and its
`input` playbook (plus `code` and `diagram` when the questions show code or
flows), then:

1. Write `.lavish/<topic>-questions.html`, reusing the styles of the existing
   `.lavish/` docs (for example `nft-purses-stage2.html`).
2. For each question give enough context to decide without opening the code:
   - what the problem is and why it matters, with the effect on users;
   - the evidence, as rendered code excerpts with `file:line` labels, or a
     diagram when the issue is a flow;
   - two to four options with their trade-offs, the recommended one first
     and labelled as recommended;
   - a form with one radio group, an optional note and a "Queue answer"
     button that queues exactly one prompt.
3. Put batches of small yes/no items in one checklist form with stable IDs.
4. Open and poll the page as the `lavish` skill describes, and tell the user
   its URL and what it asks.
5. Apply the answers, account for every queued ID, and reply on the page.

Go back to investigation and asking until no gap, risk or major decision is
open.

## 5. Write the plan

Write `.lavish/<topic>-plan.html`. Load the `lavish` skill with its `plan`,
`diagram`, `code` and `table` playbooks first. Use Mermaid for diagrams.
`.lavish/nft-purses-stage8-plan-v2.html` is a plan in the expected layout.

### Two readers

| Reader | Reads | Wants |
| --- | --- | --- |
| The reviewer (the user) | The visible part, top to bottom, once | To judge the architecture: what gets built, the main decisions, what remains risky, how the main flows run, and the components with their boundaries, concerns and APIs |
| The implementer | The collapsed sections at the bottom, while building | Everything needed to build it without asking |

Test every element: if the reviewer needs it to judge the design, it stays
visible. If only the implementer needs it, it goes in a collapsed
`<details>` at the bottom. If neither does, cut it. Validation orders, error
mappings, dependency wiring, internal helpers, function bodies, file lists,
commit steps and test tables are implementer material, however useful.

### Sections

Keep this order. Leave out a section only when it would be empty.

**Visible, for the reviewer:**

| Section | Contents |
| --- | --- |
| Header | The title, with the status (`draft` or `approved`) after it |
| Summary | Three to five bullets: what gets built and why. Then the domain terms the visible part relies on, in a "Terms used below" `<details>` collapsed by default, never an open card or list |
| Design decisions | A short table of the decisions that set scope, shape or implementation complexity: decision, choice, effect on the work |
| Risks | Only the risks that remain, not the ones investigation closed: risk and what remains |
| Flows | One sequence diagram per important flow, main path only. Its failure handling is one sentence under it |
| Types by layer | See [Types by layer](#types-by-layer) |

**Under a "For the implementer" heading, each a collapsed `<details>`:**

| Section | Contents |
| --- | --- |
| Implementation notes | Non-obvious guidance: validation order, error mapping, internal helpers, tricky snippets, dependency wiring |
| Left to the implementer | The minor details deliberately not decided, so their absence is not mistaken for a gap |
| Steps | Ordered steps, each one commit with a conventional commit title and the checks it runs |
| Tests | Table: behaviour, why it matters, where the test lives |
| Changes by file | Table: file, what changes, which step |

**Under a "Reference" heading at the very end, each a collapsed `<details>`:**

| Section | Contents |
| --- | --- |
| Branch and links | Branch and base, and links to the RFC, the issue, the earlier plans and the question pages |
| Scope | Table of what is in and what is out, with one line of reason for each |

### Types by layer

This section is how the reviewer and the architect agree on the components,
their boundaries, their concerns and their APIs. It has one heading per
layer or component the feature touches, from the lowest layer up, naming the
layer and module.

- **What it shows.** Every new or changed type that another layer or
  component holds, calls or implements, whatever its Rust visibility: all
  its fields (never `/* ... */`, since the fields show a type mixing two
  concerns or building its own dependencies), its constructor signature,
  and the traits it implements as `impl Trait for Type {}` lines. An
  existing type shows only its added or changed items, as a diff.
- **What it leaves out.** Function bodies, and the composition root
  (`HostCore`, `RuntimeServices` and similar) that builds and connects the
  components. That wiring goes in Implementation notes.
- **Rust-like pseudocode.** Keep real names, fields and the types that carry
  the design (`Weak` vs `Arc`, `dyn Trait`, a generic error type when it is a
  design choice). Drop `where` clauses, `Send + Sync` and other bounds,
  `#[async_trait]`, derives, lifetimes, `PhantomData`, `pub` and helper type
  aliases. Write `Result<T>` when the error type is not a design point. A
  one-line comment may say what an impl does.
- **One snippet per abstraction.** A snippet shows one abstraction and the
  types that only serve it, at most about 25 lines. Label it with its file
  and what it is for, for example `gap_scan.rs: passes over purse ids`.

### Format rules

- **Each part follows from the ones above.** The summary and the design
  decisions alone explain every risk. A later section never needs a term or
  decision that only appears further down.
- **No metadata in view.** The header is the title and status. No tag lines,
  badges, ids, link lists or table-of-contents rows. Branch, base, links and
  the question pages go only in Branch and links.
- **No ids.** Never refer to a question or decision by its id (`Q1`, `R2 A`).
  Say the choice or the reason in words.
- **No diagram for its own sake.** Draw one only for a message flow the
  reader would otherwise miss. No component, layer or dependency diagrams
  and no tables of components or abstractions: Types by layer carries those
  relations.
- **Writing.** Follow "Writing for people" in `AGENTS.md`. A block of prose
  is at most three short sentences; prefer a snippet, a table or a flow.
  Define a term the first time it appears. Every claim about the existing
  code carries a `file:line` reference.
- **Rendering.** Render snippets with `@pierre/diffs`: new code as a `File`,
  a changed type as a `FileDiff` with old and new contents named `*.rs`. A
  `.diff` file gets no Rust highlighting, and an `impl` line without `{}`
  breaks the highlighting of every line after it. Before showing the page,
  load it in a headless browser and look at a screenshot; a Mermaid parse
  check alone misses render errors.

### Checks before showing the plan

1. Reread the plan. Apply the reviewer test to every visible element and cut
   every sentence that helps neither reader.
2. In one message, launch two fresh `general-purpose` subagents with none of
   this conversation, giving each only the plan path:
   - **Readability:** whether the visible part alone lets it judge the
     design, what it could not follow, terms it did not know, and the
     questions it would need answered before implementing.
   - **Architecture:** it reads the code the plan names and reports
     findings with `file:line` against the
     [architecture checklist](#architecture-checklist), plus any type that
     crosses a layer boundary but is missing from Types by layer. Each
     finding comes with the change it suggests.

   Fix each real point in the plan. A point that is really a gap, changes
   scope or picks between designs goes back to [Ask the user](#4-ask-the-user).

## 6. Review with the user

Open and poll the plan as the `lavish` skill describes. Tell the user the
URL and a one-line summary. Apply feedback, reply on the page, and keep
polling until the user approves. Feedback that reopens scope goes back
through investigation and asking, not straight into the plan.

## 7. Hand off

When the user approves:

1. Set the plan's status to `Approved` and record the approval date.
2. End the Lavish sessions for the plan and its question pages.
3. Invoke the `implementer` skill with the plan path as its argument.
