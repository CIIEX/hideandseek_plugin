# Agent Rules

1. Before each session/task and after context compaction, read `IMPLEMENTATION_STATUS.md`.
2. Treat `SPECIFICATION.md` as the authoritative, complete requirements source. Read the relevant section before implementing or changing a feature.
3. Inspect the repository and existing tests before editing. Resume the first incomplete tracker item; do not redo `[x]` unless there is evidence of a defect/regression, a dependency requires it, or the user requests it.
4. Do not shorten, reinterpret, or silently relax specification requirements. If a requirement is technically impossible with public Paper/Bukkit API, document the limitation and implement the closest permitted alternative as specified. Never add a forbidden dependency.
5. After implementing an item, run the relevant checks. Mark `[x]` only when implementation AND verification are complete; record the exact test/check and observed result in the tracker.
6. Do not claim a build, test, server run, or behavior check succeeded unless it was actually executed and its result observed.
7. Preserve completed work. If later changes invalidate a completed item, change its status and record why.
