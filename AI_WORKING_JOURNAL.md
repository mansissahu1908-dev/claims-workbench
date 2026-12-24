# AI Working Journal

Assistant: Claude Code. Entries record what actually happened, in order.

## Direction given by the candidate
1. Summarise the assessment brief.
2. Proceed with Java 17 + Spring Boot and React; document everything first; keep a commit history;
   meet all deliverables.
3. Choose winget for tooling and set the commit author.

## Log
### 1. Reading the brief
- AI noted a contradiction: "backend is being built by a separate team" versus "build both".
  Recorded as assumption A1.
- AI noted the submission contact is still a placeholder.

### 2. Environment
- No Git, Java, Maven or Node were present. Installed Git, Temurin 17 and Node LTS with winget.
  winget had no Maven package; Maven was downloaded from Apache and its SHA-512 checked.

### 3. Design before code
- AI proposed scope, data model, API contract and ADRs (see `docs/`). The candidate set the stack;
  the remaining choices are AI proposals **pending candidate review**.
