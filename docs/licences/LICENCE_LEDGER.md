# Licence Ledger

One row per asset (02 §10): file, source, author, licence, proof. Release blocker R5 stays open until every asset that ships in the release build has a **Verified** row. Prototype textures and wallpapers are not releasable (02 §10, project_spec).

Rules:
- Add or update the row in the same commit as the asset (`/commit`, PR template, GIT_WORKFLOW §10).
- Own photography preferred, CC0 as fallback (project_spec). Pinterest and other web images are look references only.
- Fonts: keep a copy of the licence text in the repo next to the module that ships the font.
- The in-app Licences screen (v0.9) is built from this ledger.

Status values: **Verified** (source and licence checked, proof recorded), **Placeholder** (must be replaced before release), **Planned** (licence checked at the source, file not added yet), **Pending** (asset not made yet), **Not releasable**, **Excluded**.

## Fonts

| Asset | File in repo | Source | Author | Licence | Proof | Used by | In release | Status |
|---|---|---|---|---|---|---|---|---|
| DM Sans (variable, upright) | `spike/src/main/res/font/dm_sans.ttf` (240164 bytes, git blob `c672f98060af9b2c85fca704ebd5ad9a8717c1df`) | `google/fonts`, `ofl/dmsans/DMSans[opsz,wght].ttf` | Colophon Foundry, The DM Sans Project Authors | SIL OFL 1.1 | Licence copy `spike/licenses/DMSans-OFL.txt`; blob matches `google/fonts` | Spike S3 (`:spike`) | No (debug only) | Verified |
| Fraunces | not added | `google/fonts`, `ofl/fraunces/` | Undercase Type, Phaedra Charles, Flavia Zimbardi (The Fraunces Project Authors) | SIL OFL 1.1 | `ofl/fraunces/OFL.txt`, `METADATA.pb` `license: "OFL"` | Planned (D11) | Planned | Planned |
| Jost | not added | `google/fonts`, `ofl/jost/` | Owen Earl (The Jost Project Authors) | SIL OFL 1.1 | `ofl/jost/OFL.txt`, `METADATA.pb` `license: "OFL"` | Planned (D11) | Planned | Planned |
| Nunito | not added | `google/fonts`, `ofl/nunito/` | Vernon Adams, Cyreal, Jacques Le Bailly (The Nunito Project Authors) | SIL OFL 1.1 | `ofl/nunito/OFL.txt`, `METADATA.pb` `license: "OFL"` | Planned (D11) | Planned | Planned |
| DM Mono | not added | `google/fonts`, `ofl/dmmono/` | Colophon Foundry (The DM Mono Project Authors) | SIL OFL 1.1 | `ofl/dmmono/OFL.txt`, `METADATA.pb` `license: "OFL"` | Planned (D11) | Planned | Planned |

When a planned font is added: record the exact file, size and git blob, copy its `OFL.txt` into the repo, and set the status to Verified. DM Sans for the release build needs its own copy in the shipping module (the `:spike` copy is debug only).

## Textures and wallpapers

| Asset | File in repo | Source | Author | Licence | Proof | Used by | In release | Status |
|---|---|---|---|---|---|---|---|---|
| Linen and Denim weave, streak and fold tiles (one set per preset; 1024×1024 grayscale lossless WebP, 01 §10) | not added | Own photography (preferred) or CC0 | The user (own photos) | Own work, or CC0 | Original photo files or the CC0 source page | Fabric Engine (v0.5 E3) | Planned | Pending photography |
| Wallpapers (8 to 12, about 720×1560 WebP, vignette baked in) | not added | Own fabric photography | The user | Own work | Original photo files | Wallpaper feature | Planned | Pending photography |
| Prototype tiles (`lm`, `sk`, `wts_*`, `dts_*`) | Not committed: extracted at build time into `:spike` generated assets (`spike_tiles/*.jpg`) | Embedded in `docs/knowledge/Prototype/Fabric Studio – Linen & Denim Widgets.html` | Unknown | Unknown | None | Spike S2, S6 (`:spike`) | No (debug only) | Not releasable |
| `docs/knowledge/Photos/` (50 files) | Not committed | Web downloads, names suggest third-party sites | Unknown | Unknown | None | Nothing | No | Excluded (R5) |

## App icons

| Asset | File in repo | Source | Author | Licence | Proof | Used by | In release | Status |
|---|---|---|---|---|---|---|---|---|
| Launcher icon | `app/src/main/res/mipmap-*/ic_launcher*.webp`, `app/src/main/res/drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml` | Android Studio new-project template | Android Studio template | Template default | n/a | `:app` | Would ship if not replaced | Placeholder: replace with the app's own icon before release |

## Not covered here

Third-party code libraries (AndroidX, Glance, Hilt, Room, Timber and others) need their own notices on the in-app Licences screen (v0.9, 04_SCREENS_AND_FLOWS); they are listed with versions in the `AGENTS.md` tools table.
