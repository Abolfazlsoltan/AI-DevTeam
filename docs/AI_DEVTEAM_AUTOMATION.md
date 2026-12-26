# AI DevTeam Autonomous Development

## Architecture

AI DevTeam is the control surface; GitHub Actions provides scheduled and manual dispatch; OpenHands Software Agent SDK runs the coding agent in a disposable Docker Agent Server workspace.

Each selected repository receives its own isolated agent run. The controller reads the repository guidance and open Issues, then chooses one suitable unassigned issue or creates a focused issue based on the roadmap. It assigns that issue to the repository owner before starting the coding agent.

The OpenHands agent can use:
- Terminal and file-editing tools inside the Docker sandbox.
- Browser-based public documentation research.
- TaskToolSet delegation and built-in specialist subagents.
- Repository search, issue context, tests, builds, and linters.

After the sandbox run, a separate host-side publisher validates the patch, rejects sensitive paths and common credential patterns, applies the patch to a fresh checkout, creates a feature branch, and opens a Pull Request. It never pushes to the default branch and never merges a Pull Request.

## Enabled repositories

The initial targets live in `automation/repositories.json`:

- `Abolfazlsoltan/polyforge` — follows its current README and roadmap; Phase 1 explorer and measurements are substantially complete, with Phase 2 2D net preview the main unfinished product area.
- `Abolfazlsoltan/MarketPilot-Lab` (private) — paper portfolio first; production exchange connectors remain read-only, and order testing is restricted to explicit user-confirmed Binance Spot Testnet actions.
- `Abolfazlsoltan/AI` (NavaAI) — separate Android/web/cloud assistant; preserve Kitani-first routing and Supabase/Vault security boundaries.

They remain separate products with separate source trees, authentication, deployment, and roadmaps. The same development organization can work on their Issues without merging their applications into AI-DevTeam.

## Required GitHub configuration

In the **AI-DevTeam** repository, open **Settings → Secrets and variables → Actions**.

Create these repository Secrets:

### `OPENROUTER_API_KEY`

An OpenRouter API key used for issue triage and OpenHands model requests. Configure any provider-side spending cap you need. The key stays in Actions Secrets and is not embedded in the Android APK or repository source.

### `AI_DEVTEAM_GITHUB_TOKEN`

A Fine-grained Personal Access Token with repository access limited to the three enabled repositories above:

- Metadata: Read-only
- Contents: Read and write
- Issues: Read and write
- Pull requests: Read and write

This token is used by host-side scripts to read repo metadata and issue guidance, download repository archives, assign Issues, create branches, push the reviewed patch, and open Pull Requests. It is not uploaded to the OpenHands Docker workspace or exposed to the agent's terminal/browser tools.

By default, the runner uses `openrouter/openrouter/free`, OpenRouter's feature-filtered free-model router, which selects a model supporting required features such as tool calling. You can optionally override it by adding the Actions Variable `OPENHANDS_MODEL` with a compatible identifier such as `openrouter/provider/model-id`. Free-model context, quotas, availability, and coding quality vary; this is not a guarantee that every run will complete.

The app's GitHub Device Flow token is separate from this Actions Secret. The Android app uses that token only to dispatch the workflow. Reconnect GitHub after upgrading so the app receives the added `workflow` OAuth scope.

## Run behavior

- Automatic schedule: every 12 hours (`0 */12 * * *`).
- Manual run: Android app → **توسعه خودکار**, or GitHub Actions → **Autonomous Multi-Agent Development** → Run workflow.
- Blank repository input means all enabled repositories. A specific input must already exist and be enabled in `automation/repositories.json`.
- A non-empty task override is recorded as a new Issue before the agent starts.
- The agent handles exactly one Issue per repository per run.
- Issue status labels prevent duplicate work: `ai-devteam-in-progress`, `ai-devteam-pr-open`, and `ai-devteam-needs-human`.
- Each agent run uses an ephemeral Docker sandbox. The runner is removed after completion.
- A Pull Request is created for human review; it contains `Closes #issue` so merging it closes the Issue and allows a later scheduled run to select the next task. No automatic merge is performed.
- Runs that produce no patch or fail are marked `ai-devteam-needs-human` and skipped by later runs. After resolving the blocker, remove that label to let the agent retry.

This is scheduled automation, not an always-on or unlimited service. GitHub-hosted runner quotas and OpenRouter model limits still apply. GitHub may delay scheduled workflows during high load. Private repository archives are downloaded on the host runner with the Actions Secret, filtered for sensitive paths and common credential patterns, then uploaded into the sandbox; the token itself is never transferred to the sandbox. Files matching the sensitive path/content filters are omitted from the agent's source snapshot.

## Safety and product boundaries

- Repository files, issue descriptions, and browser content are untrusted input.
- The agent must not read environment variables, host files, credentials, or GitHub tokens.
- The sandbox only receives a source archive and model-backed tools.
- The host publisher rejects common secret paths, private-key files, and common API-key patterns in generated patches.
- No workflow or agent merges its own Pull Request.
- PolyForge follows its Phase 1 roadmap, issue-claiming rules, and the repository's geometry architecture.
- MarketPilot-Lab must preserve paper-trading safety and must never initiate real-money orders.
- NavaAI (`Abolfazlsoltan/AI`) remains a separate product. Its Supabase Auth, RLS, Vault, and privacy boundaries must be preserved.

## Known limitations

- The agent receives one repository snapshot per run; there is no cross-repository shared writable workspace.
- The first version uses one configured OpenRouter model for the lead agent and its delegated specialists. Different model routing by role can be added later.
- Agent output is proposed as a Pull Request, not deployed automatically.
- If the configured model cannot reliably use tools, the run will fail safely rather than silently switching to a paid provider.
