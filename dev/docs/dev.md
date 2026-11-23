## Development

### Prerequisites

- [Babashka](https://babashka.org/) (bb)
- Node.js (for npm dependencies)

### Setup

```bash
npm install
```

### Local Development Workflow

If you use VS Code with Joyride and Calva, open `epupp.code-workspace` and the development environment starts by itself. The Joyride workspace activation script ([.joyride/scripts/workspace_activate.cljs](../../.joyride/scripts/workspace_activate.cljs)) runs these steps in order, skipping what is already running or connected:

1. Starts the `Squint Watch` and `Unit Test Watch` tasks
2. Starts the `Squint REPL` task (port 31888) and connects Calva to it, as the `squint-repl` session
3. Starts the `Babashka REPL` task (port 31664) and connects Calva to it, as the `babashka-repl` session
4. Connects the [Scittle Dev REPL](#scittle-dev-repl)

Without Joyride, run the default build task (<kbd>Cmd/Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>B</kbd>), `Start Dev Environment`. It does steps 1-3.

**Manual alternative** (separate terminals):
```bash
bb watch              # Terminal 1: Auto-compile on save
bb test:watch         # Terminal 2: Unit test watcher
bb squint-nrepl       # Terminal 3: Squint nREPL, port 31888
bb nrepl-server 31664 # Terminal 4: Babashka nREPL
```

Then connect Calva with the `Squint REPL` and `Babashka REPL` connect sequences.

The Squint REPL lets you evaluate code in a Node.js environment, useful for testing pure functions that do not need the browser execution environment. See the [epupp-squint skill](../../.github/skills/epupp-squint/SKILL.md#testing-code-in-squint-nrepl) for details.

#### Scittle Dev REPL

For experimenting with Scittle code (the runtime used in browser pages), the project has a Joyride-based Scittle REPL, the `scittle-dev-repl` session. The Scittle runtime runs in a Joyride Flare webview, so you get a browser-like environment for testing Scittle code before it goes on real web pages.

[.joyride/scripts/scittle_repl.cljs](../../.joyride/scripts/scittle_repl.cljs) connects it, and the workspace activation script runs it for you. To connect again, for instance after closing the flare, run `Joyride: Run Workspace Script` -> `scittle_repl.cljs`.

The script connects Calva with the `Scittle Dev REPL` connect sequence. Calva then runs the WebSocket relay itself, on port 31338, and waits for a browser to connect. The script opens the flare once the relay listens, because Scittle's nREPL client connects once, when the page loads.

NB: When another process already listens on port 31338, the script shows a warning and doesn't connect. Stop that process and run the script again.

### Documentation Maintenance

For architecture and behavior drift sweeps, use the [Documentation Ground Truth Sweep Checklist](doc-ground-truth-sweep-checklist.md).

### Testing

#### Unit Tests

Run unit tests once:
```bash
bb test
```

Compile only (no tests), pass Squint args directly:
```bash
bb squint-compile src/log.cljs
bb squint-compile --paths src test --output-dir build/test
```

Start unit test watchers (Squint + Vitest in parallel):
```bash
bb test:watch
```

Unit tests use [Vitest](https://vitest.dev/) and live in `test/*.cljs`. Squint compiles them to `build/test/*.mjs` which Vitest watches and runs.

#### E2E Tests

**Default (AI Agents and Automated Testing):**
```bash
bb test:e2e  # All E2E tests in Docker (headless), includes REPL integration
```

**For humans** (headed tests with visible browser):
```bash
bb test:e2e:headed     # Run tests (builds extension first)
bb test:e2e:ui:headed  # Interactive Playwright UI
```

**Filter tests:** Pass Playwright options to any e2e task:
```bash
bb test:e2e --grep "popup"     # Run only popup tests
bb test:e2e:headed --debug     # Debug mode with inspector (headed)
```

**See [testing.md](testing.md) for:** complete testing strategy, fixtures, utilities, and troubleshooting.

### CI/CD Pipeline

GitHub Actions runs on every push and PR:

```
┌───────────────┐   ┌─────────────┐
│ build-release │   │ build-test  │  <- Parallel builds
└───────────────┘   └──────┬──────┘
                           │
                   ┌───────┴───────┐
                   ▼               ▼
            ┌────────────┐  ┌────────────┐
            │ unit-tests │  │ e2e-tests  │  <- Parallel tests
            └────────────┘  └────────────┘
                   │               │
                   └───────┬───────┘
                           ▼
                     ┌─────────┐
                     │ release │  <- On version tags only
                     └─────────┘
```

See [.github/workflows/build.yml](../../.github/workflows/build.yml) for details.

### Build

Build for all browsers (production):
```bash
bb build
```

Build for development (bumps dev version for testing):
```bash
bb build:dev
```

Build for e2e tests (dev config without version bump):
```bash
bb build:test
```

The `build:test` task uses dev config (needed for test-only message handlers like `e2e/find-tab-id`) but doesn't bump the manifest version. This prevents version drift when running e2e tests repeatedly.

Build for specific browser:
```bash
bb build:chrome
bb build:firefox
bb build:safari
```

Dev versions use 4-part format (`0.0.7.0`, `0.0.7.1`). The 4th number is the build number, bumped by `bb build:dev`.

### Load Extension Locally

**Chrome:**

0. Unpack `epupp-chrome.zip` (will unpack a `chrome` folder)
1. Go to `chrome://extensions`
2. Enable "Developer mode"
3. Click "Load unpacked"
4. Select the `chrome` folder

**Firefox:**

1. Go to `about:debugging#/runtime/this-firefox`
2. Click "Load Temporary Add-on"
3. Select any file in `epupp-firefox.zip` file

**Safari:**

1. Safari → Settings → Developer → Click "Add Temporary Extension"
2. Select the `epupp-safari.zip` file
3. Ensure the extension is enabled in Safari → Settings → Extensions

## Distribution

### Release Process

Use the automated publish workflow:

```bash
bb publish
```

This will:
1. Verify git is clean and on master branch
2. Check CHANGELOG.md has unreleased content
3. Strip build number from version (e.g., `0.0.7.8` -> `0.0.7`)
4. Update CHANGELOG with release date
5. Commit, tag `vN.N.N`, and push
6. Bump to next dev version (e.g., `0.0.8.0`)

GitHub Actions then handles the rest automatically:
1. Builds all three browser versions (Chrome, Firefox, Safari)
2. Runs unit and E2E tests
3. Creates a GitHub Release with downloadable artifacts
4. Publishes to Chrome Web Store (auto-publish)
5. Submits to Firefox AMO (with source code for review)

Safari remains manual (submit via Xcode to App Store Connect).

### Store Publishing Details

**Chrome Web Store**: The `publish_chrome` CI job uploads the zip and auto-publishes. Updates typically go live within minutes. Uses `chrome-webstore-upload-cli` with a GCP service account.

**Firefox AMO**: The `publish_firefox` CI job submits the xpi along with a `git archive` source bundle for reviewer reproducibility. AMO review is asynchronous - the CI job submits and exits without waiting. Uses `web-ext sign` with JWT API credentials.

**Safari**: Manual. Submit via Xcode to App Store Connect.

### Credential Setup (One-time)

Store publishing requires credentials stored in GitHub environment secrets:

- **`chrome-store` environment**: `CWS_SERVICE_ACCOUNT_KEY` (GCP service account JSON key), `CHROME_EXTENSION_ID` (variable)
- **`firefox-store` environment**: `AMO_API_KEY` (JWT issuer), `AMO_API_SECRET` (JWT secret)

To validate credentials without publishing, run the "Check Store Credentials" workflow manually from the Actions tab.

### Troubleshooting Publish Failures

If a publish job fails after a successful release:
- The GitHub Release and artifacts are unaffected
- Re-run only the failed job from the Actions UI (no rebuild needed)
- Check the job logs for credential or API errors
- For persistent issues, publish manually using the store dashboards as a fallback

## Related Documentation

- [testing.md](testing.md) - Test strategy and utilities
- [architecture.md](architecture.md) - Overview and navigation to the detailed architecture docs
- [userscripts-architecture.md](userscripts-architecture.md) - Userscript design decisions
- [ui.md](ui.md) - Script editor UX and ID behavior
