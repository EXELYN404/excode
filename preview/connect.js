/* Project context surfaces: onboarding entry, home row, composer pill, and the
 * two sheets that connect GitHub and pick a repo and branch.
 *
 * All state lives in `ExcodeGit`; this file only renders it. Every piece of
 * text that comes from outside (repo names, descriptions) is inserted with
 * textContent, never as markup.
 */
(function () {
  "use strict";

  const git = window.ExcodeGit;
  if (!git) return;

  const $ = (id) => document.getElementById(id);

  function el(tag, cls, text) {
    const node = document.createElement(tag);
    if (cls) node.className = cls;
    if (text !== undefined) node.textContent = text;
    return node;
  }

  function icon(name, size) {
    const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    svg.setAttribute("width", String(size || 13));
    svg.setAttribute("height", String(size || 13));
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("fill", "none");
    svg.setAttribute("stroke", "currentColor");
    svg.setAttribute("stroke-width", "2");
    svg.setAttribute("stroke-linecap", "round");
    svg.setAttribute("stroke-linejoin", "round");
    svg.setAttribute("aria-hidden", "true");
    const use = document.createElementNS("http://www.w3.org/2000/svg", "use");
    use.setAttribute("href", `#i-${name}`);
    svg.append(use);
    return svg;
  }

  /* ── shell state ────────────────────────────────────────────────────────── */

  let repoQuery = "";
  let branchQuery = "";
  let step = "repos";
  let branchRepo = null;
  let ticker = 0;
  let tokenOpen = false;

  const sheetGithub = $("sheet-github");
  const sheetRepo = $("sheet-repo");

  let fillRepos = () => {};
  let fillBranches = () => {};

  /* ── pill, home row, thread chip ────────────────────────────────────────── */

  function paintSurfaces() {
    const snapshot = git.state();
    const project = snapshot.describe;

    const pill = $("project-pill");
    const label = $("ctx-label");
    const branch = $("ctx-branch");
    if (pill && label && branch) {
      if (project && project.kind === "github") {
        label.textContent = project.label;
        branch.textContent = project.branch;
        branch.hidden = false;
        pill.classList.add("is-linked");
        pill.title = `${project.label} · ${project.branch}`;
      } else if (project && project.kind === "local") {
        label.textContent = `Local · ${project.label}`;
        branch.hidden = true;
        pill.classList.remove("is-linked");
        pill.title = project.path || "Local workspace";
      } else {
        label.textContent = "Local workspace";
        branch.hidden = true;
        pill.classList.remove("is-linked");
        pill.title = "Connect GitHub to work on a repository";
      }
    }

    const repoName = $("repo-name");
    const repoMeta = $("repo-meta");
    if (repoName && repoMeta) {
      if (project && project.kind === "github") {
        repoName.textContent = project.label;
        repoMeta.textContent = project.private ? `${project.branch} · private` : project.branch;
      } else if (snapshot.connected) {
        repoName.textContent = "Choose a repository";
        repoMeta.textContent = "Signed in as " + (snapshot.account.login || "GitHub");
      } else {
        repoName.textContent = "Connect GitHub";
        repoMeta.textContent = "Choose a repo so the agent knows the project";
      }
    }

    const folderBlock = $("folder-block");
    if (folderBlock) folderBlock.hidden = Boolean(project && project.kind === "github");

    const chip = $("thread-ctx");
    const chipLabel = $("thread-ctx-label");
    if (chip && chipLabel) {
      if (project && project.kind === "github") {
        chipLabel.textContent = `${project.label} · ${project.branch}`;
        chip.hidden = false;
      } else if (project && project.kind === "local") {
        chipLabel.textContent = `Local folder · ${project.label}`;
        chip.hidden = false;
      } else {
        chip.hidden = true;
      }
    }

    if (sheetGithub && !sheetGithub.hidden) paintGithub();
    if (sheetRepo && !sheetRepo.hidden) paintRepo();
  }

  /* ── connect sheet ──────────────────────────────────────────────────────── */

  function statusRow(text, kind) {
    const row = el("div", "gh-status" + (kind ? " is-" + kind : ""));
    row.append(el("span", "gh-dot"));
    row.append(el("span", null, text));
    return row;
  }

  function point(text) {
    const row = el("div", "gh-point");
    row.append(icon("check", 11));
    row.append(el("span", null, text));
    return row;
  }

  function hero() {
    const wrap = el("div", "gh-hero");
    const mark = el("span", "gh-mark");
    mark.append(icon("github", 20));
    const text = el("span", "gh-hero-text");
    text.append(el("b", null, "GitHub as your identity"));
    text.append(el("small", null, "No Excode account and no server in the middle: the token lives on this device and the agent works on the repo you pick."));
    wrap.append(mark, text);
    return wrap;
  }

  function paintGithubIntro() {
    const body = $("gh-body");
    body.replaceChildren();
    body.append(hero());

    const points = el("div", "gh-points");
    points.append(point("Repository and branch first, then the agent reads the project"));
    points.append(point("Token stays in the device keystore, never in the repo"));
    points.append(point("Public repos by default; private access is a separate grant"));
    body.append(points);

    const connect = el("button", "gh-btn is-primary", "Continue with GitHub");
    connect.type = "button";
    connect.id = "gh-connect";
    connect.addEventListener("click", () => git.beginDevice());
    body.append(connect);

    const toggle = el("button", "gh-btn-ghost", tokenOpen ? "Hide token field" : "Use an access token instead");
    toggle.type = "button";
    toggle.id = "gh-token-toggle";
    toggle.addEventListener("click", () => {
      tokenOpen = !tokenOpen;
      paintGithub();
    });
    body.append(toggle);

    if (tokenOpen) {
      const box = el("div", "gh-token");
      const input = el("input", "gh-token-input");
      input.type = "password";
      input.id = "gh-token-input";
      input.placeholder = "ghp_… or github_pat_…";
      input.autocomplete = "off";
      input.spellcheck = false;
      input.setAttribute("aria-label", "GitHub access token");
      const save = el("button", "gh-btn", "Use this token");
      save.type = "button";
      save.id = "gh-token-save";
      save.addEventListener("click", () => {
        if (git.useToken(input.value)) {
          tokenOpen = false;
          paintGithub();
        }
      });
      box.append(input, save);
      body.append(box);
    }

    if (git.state().error) {
      body.append(statusRow(git.state().error, "bad"));
    }

    const note = el("div", "gh-note");
    note.append(el("b", null, "Preview"));
    note.append(el("span", null, "The OAuth client for the device build is not registered yet, so this build signs you in against sample repositories. Repository data shown here is local."));
    body.append(note);
  }

  function paintGithubWaiting() {
    const body = $("gh-body");
    const snapshot = git.state();
    const device = snapshot.device || {};
    body.replaceChildren();
    body.append(hero());

    const code = el("div", "gh-code");
    code.append(el("b", null, device.userCode || "----"));
    const copy = el("button", "gh-copy");
    copy.type = "button";
    copy.id = "gh-copy";
    copy.setAttribute("aria-label", "Copy code");
    copy.append(icon("clipboard", 14));
    copy.addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(device.userCode || "");
        window.toast?.("Code copied");
      } catch (err) {
        window.toast?.("Copy the code manually", true);
      }
    });
    code.append(copy);
    body.append(code);

    const steps = el("ol", "gh-steps");
    [
      "Open github.com/login/device on any browser",
      "Enter the code above",
      "Approve the request, then come back here",
    ].forEach((text, index) => {
      const item = el("li");
      item.append(el("span", "gh-step-n", String(index + 1)));
      item.append(el("span", null, text));
      steps.append(item);
    });
    body.append(steps);

    const open = el("a", "gh-btn", "Open github.com/login/device");
    open.href = device.uri || "https://github.com/login/device";
    open.target = "_blank";
    open.rel = "noreferrer noopener";
    open.append(icon("external", 12));
    body.append(open);

    const status = statusRow("Waiting for approval…", null);
    status.id = "gh-wait-status";
    body.append(status);

    const cancel = el("button", "gh-btn-ghost", "Cancel");
    cancel.type = "button";
    cancel.addEventListener("click", () => {
      git.cancelDevice();
      paintGithub();
    });
    body.append(cancel);

    const note = el("div", "gh-note");
    note.append(el("b", null, "Scope"));
    note.append(el("span", null, `${git.scope}. The code expires in ${Math.round((device.expiresIn || 900) / 60)} minutes.`));
    body.append(note);
  }

  function paintGithubConnected() {
    const body = $("gh-body");
    const snapshot = git.state();
    const account = snapshot.account || {};
    body.replaceChildren();

    const card = el("div", "gh-account");
    const avatar = el("span", "gh-avatar", (account.login || "GH").slice(0, 2).toUpperCase());
    const text = el("span", "gh-account-text");
    text.append(el("b", null, account.name || account.login || "GitHub"));
    text.append(el("small", null, account.login || ""));
    card.append(avatar, text);
    body.append(card);

    body.append(statusRow(`Signed in · ${account.scope || git.scope}`, "ok"));

    const pick = el("button", "gh-btn is-primary", "Choose repository");
    pick.type = "button";
    pick.id = "gh-pick";
    pick.addEventListener("click", () => {
      closeGithub();
      openRepo();
    });
    body.append(pick);

    const out = el("button", "gh-btn-ghost", "Sign out and clear this device");
    out.type = "button";
    out.id = "gh-signout";
    out.addEventListener("click", () => {
      git.signOut();
      backToLocal();
      paintGithub();
      paintSurfaces();
    });
    body.append(out);

    const note = el("div", "gh-note");
    note.append(el("b", null, "Storage"));
    note.append(el("span", null, "Signing out removes the token from this device. Repositories already cloned stay as ordinary folders."));
    body.append(note);
  }

  function paintGithubError(kind) {
    const body = $("gh-body");
    body.replaceChildren();
    body.append(hero());
    body.append(statusRow(kind === "expired" ? "The code expired before it was approved" : "The request was denied on GitHub", "bad"));
    const retry = el("button", "gh-btn is-primary", "Try again");
    retry.type = "button";
    retry.id = "gh-retry";
    retry.addEventListener("click", () => git.beginDevice());
    body.append(retry);
    const back = el("button", "gh-btn-ghost", "Use an access token instead");
    back.type = "button";
    back.addEventListener("click", () => {
      tokenOpen = true;
      paintGithub();
    });
    body.append(back);
  }

  function paintGithubHead(connected) {
    const title = $("gh-title");
    const sub = $("gh-sub");
    if (!title || !sub) return;
    title.textContent = connected ? "GitHub account" : "Connect GitHub";
    sub.textContent = connected
      ? "Repositories and branches this device can reach."
      : "Choose a repository, and the agent starts from your project.";
  }

  function paintGithub() {
    if (!sheetGithub || sheetGithub.hidden) return;
    const snapshot = git.state();
    paintGithubHead(snapshot.connected);
    if (snapshot.connected) return paintGithubConnected();
    if (snapshot.phase === "waiting" || snapshot.phase === "starting") return paintGithubWaiting();
    if (snapshot.phase === "expired" || snapshot.phase === "denied") return paintGithubError(snapshot.phase);
    return paintGithubIntro();
  }

  function openGithub() {
    if (!sheetGithub) return;
    sheetGithub.hidden = false;
    tokenOpen = false;
    paintGithub();
    if (ticker) clearInterval(ticker);
    ticker = setInterval(() => {
      if (sheetGithub.hidden) return;
      const status = $("gh-wait-status");
      if (!status) return;
      const device = git.state().device;
      if (!device) return;
      const left = Math.max(0, Math.round((device.expiresIn || 900) - (Date.now() - device.startedAt) / 1000));
      status.lastChild.textContent = left > 0 ? `Waiting for approval… ${Math.floor(left / 60)}:${String(left % 60).padStart(2, "0")}` : "Code expired";
    }, 1000);
  }

  function closeGithub() {
    if (!sheetGithub) return;
    sheetGithub.hidden = true;
    if (ticker) clearInterval(ticker);
    ticker = 0;
    if (git.state().phase === "waiting") git.cancelDevice();
  }

  /* ── repo and branch picker ─────────────────────────────────────────────── */

  function repoRow(repo, active) {
    const row = el("button", "repo-row" + (active ? " is-active" : ""));
    row.type = "button";
    row.dataset.repo = `${repo.owner}/${repo.name}`;
    const main = el("span", "repo-main");
    const name = el("span", "repo-name");
    name.append(el("span", null, `${repo.owner}/${repo.name}`));
    if (repo.private) name.append(el("span", "repo-tag is-private", "private"));
    const desc = el("span", "repo-desc", repo.desc || "No description");
    const meta = el("span", "repo-meta");
    meta.append(el("span", "repo-lang-dot"));
    meta.append(el("span", null, repo.lang || "—"));
    if (repo.branch) meta.append(el("span", null, `· default ${repo.branch}`));
    main.append(name, desc, meta);
    row.append(main);
    if (active) {
      const tick = icon("check", 13);
      tick.classList.add("repo-tick");
      row.append(tick);
    }
    row.addEventListener("click", () => {
      branchRepo = repo;
      branchQuery = "";
      step = "branches";
      paintRepo();
    });
    return row;
  }

  function branchRow(name, isDefault, isActive, repo) {
    const row = el("button", "repo-row" + (isActive ? " is-active" : ""));
    row.type = "button";
    row.dataset.branch = name;
    const main = el("span", "repo-main");
    const title = el("span", "repo-name");
    title.append(icon("branch", 11));
    title.append(el("span", null, name));
    if (isDefault) title.append(el("span", "repo-tag", "default"));
    main.append(title);
    row.append(main);
    if (isActive) {
      const tick = icon("check", 13);
      tick.classList.add("repo-tick");
      row.append(tick);
    }
    row.addEventListener("click", () => {
      const { owner, name: repoName } = repo;
      git.selectRepo(owner, repoName, name);
      closeRepo();
      window.toast?.(`Agent context: ${owner}/${repoName} · ${name}`);
      if (document.getElementById("app")?.dataset.stage === "onboarding") {
        window.ExcodeFlow?.finish?.();
      }
    });
    return row;
  }

  async function paintRepo() {
    if (!sheetRepo || sheetRepo.hidden) return;
    const body = $("repo-body");
    const title = $("repo-title");
    const sub = $("repo-sub");
    const back = $("repo-back");
    body.replaceChildren();

    if (step === "branches" && branchRepo) {
      const repo = branchRepo;
      title.textContent = `${repo.owner}/${repo.name}`;
      sub.textContent = "Pick the branch the agent works on.";
      if (back) back.hidden = false;

      const search = el("input", "sheetsearch");
      search.type = "search";
      search.id = "branch-search";
      search.placeholder = "Search branches";
      search.value = branchQuery;
      search.autocomplete = "off";
      search.addEventListener("input", () => {
        branchQuery = search.value;
        fillBranches();
      });
      body.append(search);

      const list = el("div", "picklist");
      list.id = "branch-list";
      body.append(list);

      const foot = el("div", "repo-foot", "Shallow clone · depth 1. Commits go to a new branch, then a pull request.");
      body.append(foot);

      const names = await git.listBranches(repo.owner, repo.name);
      const fill = () => {
        const needle = branchQuery.trim().toLowerCase();
        list.replaceChildren();
        const shown = names.filter((name) => !needle || name.toLowerCase().includes(needle));
        if (!shown.length) {
          list.append(el("div", "repo-empty", "No branch matches that search."));
          return;
        }
        const project = git.state().project;
        shown.forEach((name) => {
          const active = Boolean(project && project.source === "github" && project.owner === repo.owner && project.name === repo.name && project.branch === name);
          list.append(branchRow(name, name === repo.branch, active, repo));
        });
      };
      fillBranches = fill;
      fill();
      return;
    }

    title.textContent = "Choose a repository";
    sub.textContent = "The agent receives the repo, its branch and top-level structure.";
    if (back) back.hidden = true;

    const search = el("input", "sheetsearch");
    search.type = "search";
    search.id = "repo-search";
    search.placeholder = "Search repositories";
    search.value = repoQuery;
    search.autocomplete = "off";
    search.addEventListener("input", () => {
      repoQuery = search.value;
      fillRepos();
    });
    body.append(search);

    const list = el("div", "picklist");
    list.id = "repo-list";
    body.append(list);

    const signout = el("button", "gh-btn-ghost", "Sign out");
    signout.type = "button";
    signout.id = "repo-signout";
    signout.addEventListener("click", () => {
      git.signOut();
      backToLocal();
      closeRepo();
      openGithub();
    });
    body.append(signout);

    const foot = el("div", "repo-foot", "Preview build · sample repositories. Signing in on the device build lists your own repos.");
    body.append(foot);

    const fill = async () => {
      const current = await git.listRepos(repoQuery);
      if (!list.isConnected) return;
      list.replaceChildren();
      if (!current.length) {
        list.append(el("div", "repo-empty", "No repository matches that search."));
        return;
      }
      const project = git.state().project;
      current.forEach((repo) => {
        const active = Boolean(project && project.source === "github" && project.owner === repo.owner && project.name === repo.name);
        list.append(repoRow(repo, active));
      });
    };
    fillRepos = fill;
    fill();
  }

  function openRepo() {
    if (!sheetRepo) return;
    if (!git.state().connected) {
      openGithub();
      return;
    }
    const project = git.state().project;
    const active = project && project.source === "github"
      ? git.repos().find((repo) => repo.owner === project.owner && repo.name === project.name)
      : null;
    step = active ? "branches" : "repos";
    branchRepo = active || null;
    branchQuery = "";
    sheetRepo.hidden = false;
    paintRepo();
  }

  function closeRepo() {
    if (!sheetRepo) return;
    sheetRepo.hidden = true;
    step = "repos";
    branchRepo = null;
  }

  /* ── wiring ─────────────────────────────────────────────────────────────── */

  function openAny() {
    if (git.state().connected) openRepo();
    else openGithub();
  }

  $("welcome-github")?.addEventListener("click", openAny);
  $("repo-picker")?.addEventListener("click", openAny);
  $("project-pill")?.addEventListener("click", openAny);
  $("thread-ctx-change")?.addEventListener("click", openAny);

  $("repo-back")?.addEventListener("click", () => {
    step = "repos";
    branchRepo = null;
    paintRepo();
  });

  [sheetGithub, sheetRepo].forEach((sheet) => {
    if (!sheet) return;
    sheet.addEventListener("click", (event) => {
      if (!event.target.closest("[data-close]")) return;
      if (sheet === sheetGithub) closeGithub();
      else closeRepo();
    });
  });

  /* Approval usually happens in another app, so resume the poll on return
     instead of treating the switch as a cancel. */
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden && git.state().phase === "waiting") git.pollNow();
  });

  let workspaceRoot = "";

  fetch("/api/state")
    .then((res) => res.json())
    .then((data) => {
      if (!data || !data.root) return;
      workspaceRoot = data.root;
      if (!git.state().project) git.selectLocal(workspaceRoot);
    })
    .catch(() => {});

  function backToLocal() {
    if (workspaceRoot) git.selectLocal(workspaceRoot);
  }

  git.on(paintSurfaces);
  paintSurfaces();

  window.ExcodeConnect = {
    openGithub,
    openRepo,
    closeGithub,
    closeRepo,
    refresh: paintSurfaces,
  };
})();
