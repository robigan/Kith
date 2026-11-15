# Agent instructions

## Write for a reader who doesn't know this codebase

Code must be clear to a human or agent reading it for the first time, without having to trace through other files
or know its history.

- **Name things after what they are.** A variable, parameter, attribute or field is named after the type or role of
  the object it holds, not after the layer underneath it. A `SharePointClient` is `sharepoint_client` (or
  `sharepoint` as a context field), not `graph_client`, even though it talks to Microsoft Graph. A protocol is named
  after what it carries (`SharePointContext` holds `sharepoint: SharePointClient`).
- **When a type is renamed or moved, rename everything that refers to it**: variables, parameters, attributes,
  context fields, test fixtures, docstrings, comments, the README and the spec. A rename that stops at the class
  name leaves misleading names behind.
- **Put code where its name says it is.** A module or package holds what its name describes; a type that is shared
  by several packages lives in a shared package, not inside one of its users.

## Specs are requirements; READMEs record divergence

The files in `docs/specs/` are software requirements specifications (SRSs). They describe how the system should
work, and agents implement from them. Each implementation module's README says how the code differs from its spec.

- **Describe the target, not the current state or the history.** Write each requirement as the system should behave.
  Don't write "replaces X", "previously", "moved from" or "today it does Y". Git keeps the history, and the README
  records the current state.
- **Mark what isn't built yet.** Label a requirement, setting or section *planned* until it is implemented. When you
  implement it, remove the label in the same change and drop the matching entry from the README.
- **Record divergence in the module's README**, under "Differences from the spec": requirements not built yet, and
  deliberate departures with the reason (e.g. `src/channels/graph_mail/README.md`). Keep it in step with the code
  whenever either changes.
- **Each spec stands alone.** A reader must be able to understand one spec without opening another. Don't cite
  another spec's sections or requirement IDs. When a change affects several components, write it into each affected
  spec in that spec's own terms, even if that repeats something.
- **Keep section numbers and requirement IDs stable.** Code and READMEs cite them (`spec §5.2`, `FR-NTF-06`). Add new
  sections or IDs rather than renumbering. If something must be renumbered, update every citation.
- **Mark what hasn't been verified.** Behaviour taken from Microsoft's documentation but not yet tested against the
  tenant is marked ⚠ and listed in the spec's verification section until it is confirmed.
