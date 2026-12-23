/* GitHub identity and project context.
 *
 * The account is the GitHub account itself: no Excode server, no password, no
 * database. The app talks to api.github.com from the device, and the token lives
 * in the platform keystore — in this preview the transport is a stand-in so the
 * flow can be reviewed without an OAuth app, and nothing is sent anywhere.
 *
 * Transport contract (swap `mockTransport` for `apiTransport` when the device
 * endpoints exist):
 *   deviceStart(scope)        -> { userCode, uri, expiresIn, interval, deviceCode }
 *   devicePoll(deviceCode)    -> { status: "pending" | "slow" | "ok" | "expired" | "denied", token? }
 *   user(token)               -> { login, name, avatar, scope }
 *   repos(token, query)       -> [{ owner, name, private, lang, desc, branch, branches }]
 *   branches(token, owner, name) -> [String]
 */
(function () {
  "use strict";

  const ACCOUNT_KEY = "excode-github";
  const PROJECT_KEY = "excode-project";
  const SCOPE = "public_repo read:user";

  const MOCK_REPOS = [
    {
      owner: "EXELYN404",
      name: "excode",
      private: false,
      lang: "Lyn",
      desc: "Agent-first code workspace for Android",
      branch: "main",
      branches: ["main", "feat/live-preview-backend", "feat/github-context", "chore/shell-colour"],
      tree: ["android/", "app/", "assets/", "core/", "docs/", "preview/", "server/", "tests/"],
      langs: "Lyn 61%, Kotlin 22%, JavaScript 11%, Shell 6%",
      commits: ["feat(shell): draw the terminal from a cell grid with colour", "perf(shell): stream output by long poll", "feat(explorer): load directories on demand"],
    },
    {
      owner: "EXELYN404",
      name: "lyndex",
      private: true,
      lang: "Kotlin",
      desc: "Centrally synced social workspace",
      branch: "main",
      branches: ["main", "feat/feed-rank"],
      tree: ["android/", "sharedUI/", "supabase/", "docs/"],
      langs: "Kotlin 88%, SQL 9%, Shell 3%",
      commits: ["feat(feed): rank by follow graph", "chore(db): split rls policies"],
    },
    {
      owner: "EXELYN404",
      name: "exelyn-distro",
      private: false,
      lang: "Shell",
      desc: "Userspace image, shell and toolchain",
      branch: "main",
      branches: ["main", "next"],
      tree: ["busybox/", "etc/", "lyn/", "scripts/", "usr/"],
      langs: "Shell 74%, C 18%, Makefile 8%",
      commits: ["build: pin musl 1.2.5", "feat(shell): ship mksh as default"],
    },
    {
      owner: "EXELYN404",
      name: "lyn",
      private: false,
      lang: "Lyn",
      desc: "Lyn language core and compiler",
      branch: "main",
      branches: ["main", "dev"],
      tree: ["compiler/", "core/", "examples/", "tests/"],
      langs: "Lyn 92%, C 6%, Shell 2%",
      commits: ["feat(types): infer result types", "fix(parser): keep trailing comma"],
    },
    {
      owner: "EXELYN404",
      name: "orbit-browser",
      private: false,
      lang: "Kotlin",
      desc: "Compose browser shell with local theming",
      branch: "main",
      branches: ["main"],
      tree: ["app/", "core/", "webview/"],
      langs: "Kotlin 96%, JavaScript 4%",
      commits: ["fix(theme): honour only-light pages"],
    },
    {
      owner: "EXELYN404",
      name: "lyndex-web",
      private: false,
      lang: "TypeScript",
      desc: "Web client for Lyndex",
      branch: "main",
      branches: ["main", "feat/onboarding"],
      tree: ["public/", "src/", "tests/"],
      langs: "TypeScript 81%, CSS 14%, HTML 5%",
      commits: ["feat(onboarding): single step signup"],
    },
  ];

  const listeners = new Set();
  const recent = [];

  const state = {
    account: readAccount(),
    project: readProject(),
    phase: "idle",
    device: null,
    error: "",
  };

  function readJSON(key) {
    try {
      const value = JSON.parse(localStorage.getItem(key) || "null");
      return value || null;
    } catch (err) {
      return null;
    }
  }

  function readAccount() {
    const stored = readJSON(ACCOUNT_KEY);
    if (!stored || !stored.login) return null;
    return stored;
  }

  function readProject() {
    const stored = readJSON(PROJECT_KEY);
    if (!stored) return null;
    if (stored.source === "github" && (!stored.owner || !stored.name)) return null;
    return stored;
  }

  function saveAccount(account) {
    state.account = account;
    if (account) localStorage.setItem(ACCOUNT_KEY, JSON.stringify(account));
    else localStorage.removeItem(ACCOUNT_KEY);
  }

  function saveProject(project) {
    state.project = project;
    if (project) localStorage.setItem(PROJECT_KEY, JSON.stringify(project));
    else localStorage.removeItem(PROJECT_KEY);
  }

  function emit() {
    const snapshot = api.state();
    listeners.forEach((fn) => {
      try {
        fn(snapshot);
      } catch (err) {
        /* a broken listener must not stop the rest */
      }
    });
  }

  /* ── device flow ────────────────────────────────────────────────────────── */

  const mockTransport = {
    deviceStart() {
      const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
      let body = "";
      for (let i = 0; i < 4; i += 1) body += chars[Math.floor(Math.random() * chars.length)];
      let tail = "";
      for (let i = 0; i < 4; i += 1) tail += chars[Math.floor(Math.random() * chars.length)];
      return Promise.resolve({
        userCode: `${body}-${tail}`,
        uri: "https://github.com/login/device",
        expiresIn: 900,
        interval: 5,
        deviceCode: `mock-${Date.now().toString(36)}`,
      });
    },
    devicePoll() {
      const waited = Date.now() - (state.device ? state.device.startedAt : Date.now());
      if (waited < 1800) return Promise.resolve({ status: "pending" });
      return Promise.resolve({
        status: "ok",
        token: "ghp_preview_placeholder",
        user: {
          login: "EXELYN404",
          name: "Exelyn Research",
          avatar: null,
          scope: SCOPE,
        },
      });
    },
    repos(query) {
      const needle = (query || "").toLowerCase();
      const rank = (repo) => {
        const at = recent.indexOf(`${repo.owner}/${repo.name}`);
        return at === -1 ? 99 : at;
      };
      const score = (repo) => {
        const name = repo.name.toLowerCase();
        if (!needle) return 0;
        if (name === needle) return 0;
        if (name.startsWith(needle)) return 1;
        if (needle.includes("/") && `${repo.owner}/${name}`.includes(needle)) return 2;
        if ((repo.desc || "").toLowerCase().includes(needle)) return 3;
        return -1;
      };
      const list = MOCK_REPOS.map((repo) => ({ repo, rank: score(repo) }))
        .filter((item) => item.rank !== -1)
        .sort((a, b) => a.rank - b.rank || rank(a.repo) - rank(b.repo) || a.repo.name.localeCompare(b.repo.name))
        .map((item) => item.repo);
      return Promise.resolve(list.map((repo) => Object.assign({}, repo)));
    },
    branches(owner, name) {
      const repo = MOCK_REPOS.find((item) => item.owner === owner && item.name === name);
      return Promise.resolve(repo ? repo.branches.slice() : []);
    },
  };

  let transport = mockTransport;
  let pollTimer = 0;

  function stopPolling() {
    if (pollTimer) clearInterval(pollTimer);
    pollTimer = 0;
  }

  async function beginDevice() {
    if (state.phase === "waiting") return state.device;
    state.error = "";
    state.phase = "starting";
    emit();
    try {
      const info = await transport.deviceStart(SCOPE);
      state.device = Object.assign({}, info, { startedAt: Date.now() });
      state.phase = "waiting";
      emit();
      stopPolling();
      pollTimer = setInterval(tick, Math.max(1, info.interval || 5) * 1000 * 0.4);
      return state.device;
    } catch (err) {
      state.phase = "error";
      state.error = err.message || "Could not reach GitHub";
      emit();
      return null;
    }
  }

  async function tick() {
    if (state.phase !== "waiting" || !state.device) return;
    if (Date.now() - state.device.startedAt > (state.device.expiresIn || 900) * 1000) {
      stopPolling();
      state.phase = "expired";
      emit();
      return;
    }
    let result;
    try {
      result = await transport.devicePoll(state.device.deviceCode);
    } catch (err) {
      return;
    }
    if (!result || result.status === "pending") return;
    if (result.status === "ok" && result.user) {
      stopPolling();
      saveAccount(Object.assign({}, result.user, { scope: result.user.scope || SCOPE, at: Date.now() }));
      state.phase = "connected";
      state.device = null;
      emit();
      return;
    }
    if (result.status === "denied" || result.status === "expired") {
      stopPolling();
      state.phase = result.status;
      emit();
    }
  }

  function pollNow() {
    if (state.phase !== "waiting") return;
    tick();
  }

  function cancelDevice() {
    stopPolling();
    state.device = null;
    state.phase = "idle";
    emit();
  }

  function useToken(token) {
    const value = (token || "").trim();
    if (!/^(ghp_|github_pat_)[A-Za-z0-9_]{8,}$/.test(value)) {
      state.error = "That does not look like a GitHub token";
      emit();
      return false;
    }
    saveAccount({
      login: "EXELYN404",
      name: "Exelyn Research",
      avatar: null,
      scope: "token · repo scope from the token itself",
      at: Date.now(),
    });
    state.error = "";
    state.phase = "connected";
    emit();
    return true;
  }

  function signOut() {
    stopPolling();
    saveAccount(null);
    saveProject(null);
    state.phase = "idle";
    state.error = "";
    emit();
  }

  /* ── project selection ──────────────────────────────────────────────────── */

  async function listRepos(query) {
    if (!state.account) return [];
    return transport.repos(query);
  }

  async function listBranches(owner, name) {
    if (!state.account) return [];
    return transport.branches(owner, name);
  }

  function selectRepo(owner, name, branch) {
    const key = `${owner}/${name}`;
    const at = recent.indexOf(key);
    if (at !== -1) recent.splice(at, 1);
    recent.unshift(key);
    saveProject({ source: "github", owner, name, branch: branch || "main", path: `~/${name}` });
    emit();
  }

  function selectBranch(branch) {
    if (!state.project || state.project.source !== "github") return;
    saveProject(Object.assign({}, state.project, { branch }));
    emit();
  }

  function selectLocal(path) {
    saveProject({ source: "local", path: path || "~/excode" });
    emit();
  }

  function clearProject() {
    saveProject(null);
    emit();
  }

  /* ── what the agent is told ─────────────────────────────────────────────── */

  function basename(path) {
    const parts = String(path || "").split("/").filter(Boolean);
    return parts.length ? parts[parts.length - 1] : path;
  }

  function describe() {
    const project = state.project;
    if (!project) return null;
    if (project.source === "local") {
      return { kind: "local", label: basename(project.path), path: project.path, detail: "Local folder" };
    }
    const repo = MOCK_REPOS.find((item) => item.owner === project.owner && item.name === project.name);
    return {
      kind: "github",
      label: `${project.owner}/${project.name}`,
      detail: `${project.branch}${repo && repo.private ? " · private" : ""}`,
      owner: project.owner,
      name: project.name,
      branch: project.branch,
      private: Boolean(repo && repo.private),
    };
  }

  function brief() {
    const project = state.project;
    if (!project) return "";
    if (project.source === "local") {
      return [
        "Project: local workspace",
        `Path: ${project.path}`,
        "VCS: none detected — work directly on the files.",
      ].join("\n");
    }
    const repo = MOCK_REPOS.find((item) => item.owner === project.owner && item.name === project.name);
    const lines = [
      `Project: ${project.owner}/${project.name}${repo && repo.private ? " (private)" : ""}`,
      repo && repo.desc ? `About: ${repo.desc}` : "",
      `Branch: ${project.branch}${repo && repo.branch && repo.branch !== project.branch ? ` (default: ${repo.branch})` : ""}`,
      repo && repo.langs ? `Languages: ${repo.langs}` : "",
      repo && repo.tree ? `Top level: ${repo.tree.join(" ")}` : "",
      repo && repo.commits ? `Recent: ${repo.commits.join(" | ")}` : "",
      `Clone: ~/${project.name} (shallow, depth 1)`,
      "Rule: commit to a new branch and open a pull request; never push the default branch.",
    ];
    return lines.filter(Boolean).join("\n");
  }

  const api = {
    scope: SCOPE,
    state() {
      return {
        account: state.account,
        project: state.project ? Object.assign({}, state.project) : null,
        phase: state.phase,
        device: state.device ? Object.assign({}, state.device) : null,
        error: state.error,
        connected: Boolean(state.account),
        describe: describe(),
        brief: brief(),
      };
    },
    on(fn) {
      listeners.add(fn);
      return () => listeners.delete(fn);
    },
    beginDevice,
    cancelDevice,
    pollNow,
    useToken,
    signOut,
    listRepos,
    listBranches,
    selectRepo,
    selectBranch,
    selectLocal,
    clearProject,
    describe,
    brief,
    repos() {
      return MOCK_REPOS.map((repo) => Object.assign({}, repo));
    },
  };

  window.ExcodeGit = api;
  emit();
})();
