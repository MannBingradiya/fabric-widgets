# GitHub settings — fabric-widgets (manual)

Instructions only. Nothing here is enabled by CI or by Claude, with one exception: Claude turned off "Automatically delete head branches" with the maintainer's approval (before #29). A maintainer with admin rights applies each setting in the GitHub web UI (Settings tab of the repo). Labels: **[Verify]** = check the current GitHub docs or UI before relying on it.

## 1. State read through the GitHub API during CI setup (issue #17)
| Setting | Value read |
|---|---|
| Visibility / plan | Private, GitHub Free (personal account) |
| Default branch | `main` |
| Merge methods | squash: on, merge commit: on, rebase: off |
| Squash commit title | `COMMIT_OR_PR_TITLE` |
| Delete head branch after merge | on at setup; now **off** (§3) |
| Actions | enabled, all actions allowed, SHA pinning not required |
| Workflow `GITHUB_TOKEN` default | read; Actions cannot approve PRs |
| Rulesets, branch protection | not available: API 403 "Upgrade to GitHub Pro or make this repository public" |
| Environments | none |

## 2. What the plan allows (private, user-owned repo)
| Feature | Free | Pro | Public repo (any plan) |
|---|---|---|---|
| Rulesets / branch protection (require PR, block force push and deletion, required checks) | No | Yes | Yes |
| Environments and environment secrets | No [Verify] | Yes | Yes |
| Environment required reviewers | No | No; private repos need Enterprise [Verify] | Yes |
| Code scanning (CodeQL), Dependency Review action | No (needs Advanced Security; orgs only) [Verify] | No [Verify] | Yes |
| Secret scanning and push protection | No | No | Yes |
| Actions minutes for private repos | 2,000 / month [Verify] | 3,000 / month [Verify] | Free for public |

Until rulesets are available, protection is: local hooks (`.githooks`), the red/green "CI Gate" and "Rules Gate" checks, gitleaks in CI, and the "merge #N" rule.

## 3. Settings to apply now (work on Free)
1. **Settings → General → Pull Requests**
   - Allow squash merging: on, default message **Pull request title** (squash commit then matches the checked PR title).
   - Allow merge commits: on (promotion and hotfix PRs). Allow rebase merging: off.
   - Always suggest updating pull request branches: on.
   - Automatically delete head branches: **off** (already off). Keep it off: `dev` is the head branch of every `dev → prod` PR, and without branch protection GitHub could delete it on merge [Verify]. Delete short-lived branches when their PR is merged.
   - Promotion and hotfix PRs: choose **Create a merge commit** from the arrow next to the merge button. GitHub Free cannot enforce the method per branch.
2. **Settings → Actions → General**
   - Actions permissions: allow actions and reusable workflows; tick **Require actions to be pinned to a full-length commit SHA** [Verify option name]. All workflows already pin SHAs.
   - Workflow permissions: **Read repository contents** (already); leave "Allow GitHub Actions to create and approve pull requests" off (already off).
   - Fork pull request workflows: require approval for all outside collaborators.
3. **Settings → Code security**: leave Dependabot off (alerts, security updates and version updates). The project does not use Dependabot (#26).
4. **Settings → Secrets and variables → Actions**
   - Nothing needed today. When `release.yml` is built, it will ask for the signing values; proposed names (to be confirmed then): `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` [Assumption]. Never put them in the repo or logs.
5. **Collaborators**: add Dev B and Dev C with Write, not Admin, when they join.

Repo creation, default branch `main` and the `main`, `dev`, `prod` branches already exist. For a fresh copy: create an empty private repo `fabric-widgets`, push `main`, then `git push origin main:dev main:prod` from the same commit, and set the default branch to `main`.

## 4. Rulesets, once available (GitHub Pro or a public repo)
Settings → Rules → Rulesets → New branch ruleset. One ruleset per permanent branch; **bypass list empty** (no admin bypass). `hotfix/*` and other short-lived branches get **no** ruleset, so direct pushes to them work; their PRs into `prod` are covered by the `prod` ruleset.

| Rule | `main` | `dev` | `prod` |
|---|---|---|---|
| Enforcement | Active | Active | Active |
| Target | `main` | `dev` | `prod` |
| Restrict deletions | on | on | on |
| Block force pushes | on | on | on |
| Require a pull request (blocks direct pushes) | on | on | on |
| Required approvals | 0 while solo; 1 with the team | 0 while solo; 1 with the team | 0 while solo; 2 with the team (GIT_WORKFLOW §7) |
| Dismiss stale approvals on new commits | on | on | on |
| Require conversation resolution | on | on | on |
| Allowed merge methods | Squash | Merge | Merge |
| Required status checks | `CI Gate`, `Rules Gate` | `CI Gate`, `Rules Gate` | `CI Gate`, `Rules Gate` |
| Require branches to be up to date | on | on | on |

Notes:
- With 1 required approval, the PR author cannot approve their own PR; a solo maintainer would be locked out, hence 0 while solo.
- Add each status check after it has run once on a PR (it then appears in the picker). Use the job names exactly: `CI Gate`, `Rules Gate`.
- After enabling, run the tests in step 8 of the CI plan to prove each rule works.

## 5. Production environment (release, later)
Settings → Environments → New environment `production`: required reviewer = release owner, deployment branches = `prod` only, environment secrets for signing. On a private repo, required reviewers need GitHub Enterprise [Verify]; on Pro, use the environment for secrets and branch limits only, and keep `release.yml` on manual `workflow_dispatch` run by the release owner.

## 6. Code and secret scanning (later)
Only possible if the repo becomes public or moves to an organization with Advanced Security. Then: Settings → Code security → CodeQL default setup (languages: Java/Kotlin [Verify]), secret scanning and push protection on, and add a `security.yml` with the Dependency Review action. Until then gitleaks in `repo-rules.yml` scans PRs (it does not block pushes).
