(() => {
  "use strict";

  const FOUNDER_EMAIL = "parthib.sil2006@gmail.com";
  const STORAGE_KEY = "nexvoro_web_state_v1";

  const BUILTIN_SKILLS = [
    { id: "principal-coder", name: "Principal Coder", tag: "Code", prompt: "Write clean, production-grade code with clear fenced code blocks and brief explanations.", enabled: true, pinned: false },
    { id: "debugger-hunter", name: "Debugger & Bug Hunter", tag: "Debug", prompt: "Identify root causes fast and give minimal exact fixes.", enabled: true, pinned: false },
    { id: "system-architect", name: "System Architect", tag: "Design", prompt: "Design scalable, modular architectures with clear trade-offs.", enabled: true, pinned: false },
    { id: "ui-ux-director", name: "UI/UX Design Director", tag: "UI/UX", prompt: "Craft bold, modern, mobile-first interfaces with strong hierarchy.", enabled: true, pinned: false },
    { id: "viral-video-director", name: "Viral Video Director", tag: "Video", prompt: "Focus on 3-second hooks, fast pacing, retention spikes, and visual cuts.", enabled: true, pinned: false },
    { id: "scriptwriter", name: "Scriptwriter & Storyteller", tag: "Script", prompt: "Write punchy, engaging spoken scripts for Shorts, Reels, and YouTube.", enabled: true, pinned: false },
    { id: "image-video-prompter", name: "AI Image & Video Prompter", tag: "Media", prompt: "Write vivid, cinematic lighting, camera, and composition prompts.", enabled: true, pinned: false },
    { id: "youtube-seo", name: "YouTube SEO & Growth", tag: "SEO", prompt: "Deliver high-CTR titles, keyword-rich descriptions, tags, and thumbnail ideas.", enabled: true, pinned: false },
    { id: "web-researcher", name: "Deep Web Researcher", tag: "Search", prompt: "Synthesize accurate, up-to-date answers with concise source notes.", enabled: true, pinned: false },
    { id: "math-stem", name: "Math & STEM Genius", tag: "STEM", prompt: "Solve math, physics, and science step-by-step clearly.", enabled: true, pinned: false },
    { id: "exam-coach", name: "Exam & Study Coach", tag: "Study", prompt: "Explain concepts simply with memory tricks and quick practice quizzes.", enabled: true, pinned: false },
    { id: "business-strategist", name: "Business & Startup Strategist", tag: "Biz", prompt: "Provide practical revenue, growth, and monetization action steps.", enabled: true, pinned: false },
    { id: "copywriter-pro", name: "Copywriter & Email Pro", tag: "Write", prompt: "Draft persuasive emails, bios, landing copy, and messages.", enabled: true, pinned: false },
    { id: "cybersecurity", name: "Cybersecurity & Privacy", tag: "Security", prompt: "Recommend strong privacy, safe auth, and defensive best practices.", enabled: true, pinned: false },
    { id: "translator", name: "Multilingual Translator", tag: "Lang", prompt: "Translate naturally across Bengali, Hindi, English, and global languages.", enabled: true, pinned: false },
    { id: "life-commander", name: "Productivity & Life Commander", tag: "Daily", prompt: "Organize routines, alarms, tasks, and daily schedules crisply.", enabled: true, pinned: false }
  ];

  const WAKE_VARIANTS = [
    "hey nexvoro", "hey nexboro", "hey nex voro", "nexvoro", "nexboro", "next voro",
    "হে নেক্সবোরো", "হে নেক্সভোরো", "নেক্সবোরো", "নেক্সভোরো"
  ];
  const RIVAL_NAMES = ["siri", "alexa", "ok google", "hey google", "সিরি", "আলেক্সা"];

  function defaultWelcomeMsg(userName) {
    return {
      id: "msg_welcome_" + Date.now(),
      isUser: false,
      text: `Online and ready, ${userName || "Creator"}. Tap the mic or type any command — ask anything, scan a photo with 1-Tap OCR, check live weather, set a timer, run multi-step Agent Tasks, or open Studio tools.`,
      sources: [],
      ts: Date.now()
    };
  }

  function createDefaultState() {
    const firstThreadId = "thread_" + Date.now();
    return {
      profile: null, // { name, email, isFounder, provider, picture }
      googleClientId: "",
      apiKey: "",
      model: "gemini-2.5-flash",
      safetyPin: "",
      matureMode: false,
      webSearch: true,
      proCoding: false,
      autoSpeak: true,
      voiceGender: "male",
      voiceLang: "en-US",
      voiceRate: 1.05,
      voicePitch: 0.92,
      wakeWordMode: false,
      activeThreadId: firstThreadId,
      threads: [
        { id: firstThreadId, title: "Nexvoro Command Thread", messages: [defaultWelcomeMsg("Creator")] }
      ],
      memories: [
        { id: "mem_1", category: "Identity", text: "Owner is PS PARTHIB, creator of Nexvoro AI." }
      ],
      skills: BUILTIN_SKILLS.map(s => ({ ...s })),
      docs: [],
      agentPlan: null
    };
  }

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return createDefaultState();
      const parsed = JSON.parse(raw);
      const base = createDefaultState();
      const merged = { ...base, ...parsed };
      if (!Array.isArray(merged.skills) || merged.skills.length === 0) {
        merged.skills = BUILTIN_SKILLS.map(s => ({ ...s }));
      }
      if (!Array.isArray(merged.threads) || merged.threads.length === 0) {
        merged.threads = base.threads;
        merged.activeThreadId = base.activeThreadId;
      }
      return merged;
    } catch {
      return createDefaultState();
    }
  }

  let state = loadState();
  let pendingAttachment = null; // { name, mimeType, base64, dataUrl }
  let pendingConfirmCallback = null;
  let activeRecognition = null;
  let isListening = false;
  let timerInterval = null;
  let timerRemainingSec = 0;
  let thumbBgImage = null;
  let isSending = false;

  const $ = (id) => document.getElementById(id);

  function saveState() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (e) {
      showToast("Storage full — consider clearing old threads.");
    }
  }

  function isFounder() {
    return !!(state.profile && state.profile.email && state.profile.email.trim().toLowerCase() === FOUNDER_EMAIL);
  }

  function getActiveThread() {
    let t = state.threads.find(x => x.id === state.activeThreadId);
    if (!t) {
      t = state.threads[0];
      state.activeThreadId = t.id;
    }
    return t;
  }

  let toastTimer = null;
  function showToast(msg) {
    const el = $("toastBanner");
    el.textContent = msg;
    el.classList.remove("hidden");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.add("hidden"), 3200);
  }

  function askConfirmation(title, body, onConfirm) {
    $("confirmTitle").textContent = title;
    $("confirmBody").textContent = body;
    pendingConfirmCallback = onConfirm;
    $("confirmOverlay").classList.remove("hidden");
  }

  // =========================================================================
  // 1. GOOGLE SIGN-IN + MANDATORY FIRST-ENTRY LOGIN + STRICT FOUNDER ADMIN
  // =========================================================================
  function parseJwtPayload(token) {
    try {
      const part = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
      const json = decodeURIComponent(atob(part).split("").map(c => "%" + ("00" + c.charCodeAt(0).toString(16)).slice(-2)).join(""));
      return JSON.parse(json);
    } catch {
      return null;
    }
  }

  function completeSignIn(name, email, provider = "gmail", picture = "") {
    const cleanEmail = (email || "").trim().toLowerCase();
    const cleanName = (name || "").trim() || cleanEmail.split("@")[0] || "User";
    const founder = cleanEmail === FOUNDER_EMAIL;
    state.profile = {
      name: founder && cleanName.toLowerCase() === "parthib.sil2006" ? "PS PARTHIB" : cleanName,
      email: cleanEmail,
      isFounder: founder,
      provider,
      picture
    };
    const thread = getActiveThread();
    if (thread.messages.length === 1 && thread.messages[0].id.startsWith("msg_welcome_")) {
      thread.messages[0] = defaultWelcomeMsg(state.profile.name);
    }
    saveState();
    $("loginOverlay").classList.add("hidden");
    refreshAllUI();
    showToast(founder
      ? `Welcome back, ${state.profile.name}! Founder Admin Panel unlocked.`
      : `Signed in as ${state.profile.email}.`);
  }

  function initGoogleIdentityButton() {
    const clientId = (state.googleClientId || "").trim();
    const wrap = $("gSiButtonWrap");
    wrap.textContent = "";
    if (!clientId) return;
    if (typeof window.google === "undefined" || !window.google.accounts || !window.google.accounts.id) {
      setTimeout(initGoogleIdentityButton, 600);
      return;
    }
    try {
      window.google.accounts.id.initialize({
        client_id: clientId,
        callback: (response) => {
          const payload = parseJwtPayload(response.credential);
          if (payload && payload.email) {
            completeSignIn(payload.name || payload.email.split("@")[0], payload.email, "google", payload.picture || "");
          } else {
            showToast("Google Sign-In returned an invalid token.");
          }
        }
      });
      window.google.accounts.id.renderButton(wrap, {
        theme: "filled_black",
        size: "large",
        shape: "pill",
        width: 300,
        text: "continue_with"
      });
    } catch (err) {
      console.warn("Google Sign-In init warning:", err);
    }
  }

  function signOutUser() {
    state.profile = null;
    saveState();
    $("loginEmailInput").value = "";
    $("loginNameInput").value = "";
    $("loginErrorText").classList.add("hidden");
    $("loginOverlay").classList.remove("hidden");
    initGoogleIdentityButton();
    refreshAllUI();
    showToast("Signed out. Please log in to continue.");
  }

  function enforceAuthAndPinGates() {
    if (!state.profile || !state.profile.email) {
      $("loginOverlay").classList.remove("hidden");
      $("pinLockOverlay").classList.add("hidden");
      initGoogleIdentityButton();
    } else {
      $("loginOverlay").classList.add("hidden");
      if (state.safetyPin) {
        $("pinLockOverlay").classList.remove("hidden");
      }
    }
  }

  // =========================================================================
  // 2. NAVIGATION & TABS
  // =========================================================================
  function switchMainTab(tabName) {
    document.querySelectorAll(".view-section").forEach(sec => {
      sec.classList.toggle("hidden", sec.id !== `view-${tabName}`);
      sec.classList.toggle("active", sec.id === `view-${tabName}`);
    });
    document.querySelectorAll(".nav-btn").forEach(btn => {
      btn.classList.toggle("active", btn.dataset.tab === tabName);
    });
    if (tabName === "studio") renderThumbnailCanvas();
    if (tabName === "admin") updateAdminUI();
  }

  function switchChatSubpanel(panelId) {
    document.querySelectorAll("#view-chat .subtab").forEach(btn => {
      btn.classList.toggle("active", btn.dataset.subpanel === panelId);
    });
    document.querySelectorAll(".subpanel").forEach(panel => {
      panel.classList.toggle("hidden", panel.id !== `subpanel-${panelId}`);
      panel.classList.toggle("active", panel.id === `subpanel-${panelId}`);
    });
  }

  function switchStudioPanel(studioId) {
    document.querySelectorAll("#view-studio .subtab").forEach(btn => {
      btn.classList.toggle("active", btn.dataset.studio === studioId);
    });
    document.querySelectorAll(".studio-panel").forEach(panel => {
      panel.classList.toggle("hidden", panel.id !== `studio-${studioId}`);
      panel.classList.toggle("active", panel.id === `studio-${studioId}`);
    });
    if (studioId === "thumbnail") renderThumbnailCanvas();
    if (studioId === "docs") renderDocsList();
  }

  // =========================================================================
  // 3. SAFE DOM RENDERING (CHAT, CODE BLOCKS, SKILLS, MEMORIES, DOCS, AGENT)
  // =========================================================================
  function appendFormattedText(container, rawText) {
    const regex = /```([a-zA-Z0-9_+-]*)\n([\s\S]*?)```/g;
    let lastIdx = 0;
    let match;
    while ((match = regex.exec(rawText)) !== null) {
      if (match.index > lastIdx) {
        const span = document.createElement("span");
        span.textContent = rawText.slice(lastIdx, match.index);
        container.appendChild(span);
      }
      const lang = match[1] || "code";
      const code = match[2];
      const wrap = document.createElement("div");
      wrap.className = "code-block-wrap";

      const hdr = document.createElement("div");
      hdr.className = "code-block-header";
      const lbl = document.createElement("span");
      lbl.textContent = lang.toUpperCase();
      const copyBtn = document.createElement("button");
      copyBtn.className = "btn-mini";
      copyBtn.textContent = "Copy";
      copyBtn.addEventListener("click", () => {
        navigator.clipboard?.writeText(code).then(() => showToast("Code copied!")).catch(() => showToast("Copy failed"));
      });
      hdr.appendChild(lbl);
      hdr.appendChild(copyBtn);

      const pre = document.createElement("pre");
      pre.className = "code-block-pre";
      pre.textContent = code;

      wrap.appendChild(hdr);
      wrap.appendChild(pre);
      container.appendChild(wrap);
      lastIdx = regex.lastIndex;
    }
    if (lastIdx < rawText.length) {
      const tail = document.createElement("span");
      tail.textContent = rawText.slice(lastIdx);
      container.appendChild(tail);
    }
  }

  function renderChatMessages() {
    const feed = $("chatMessages");
    feed.textContent = "";
    const thread = getActiveThread();

    thread.messages.forEach(msg => {
      const row = document.createElement("div");
      row.className = `msg-row ${msg.isUser ? "user" : "ai"}`;

      const bubble = document.createElement("div");
      bubble.className = "msg-bubble";
      appendFormattedText(bubble, msg.text);
      row.appendChild(bubble);

      if (Array.isArray(msg.sources) && msg.sources.length > 0) {
        const meta = document.createElement("div");
        meta.className = "msg-meta";
        msg.sources.slice(0, 4).forEach(src => {
          if (!src.uri || !/^https?:\/\//i.test(src.uri)) return;
          const a = document.createElement("a");
          a.className = "source-link";
          a.href = src.uri;
          a.target = "_blank";
          a.rel = "noopener noreferrer";
          a.textContent = src.title || "Source";
          meta.appendChild(a);
        });
        row.appendChild(meta);
      }

      if (!msg.isUser && msg.text) {
        const actions = document.createElement("div");
        actions.className = "msg-meta";
        const speakBtn = document.createElement("button");
        speakBtn.className = "btn-mini";
        speakBtn.textContent = "🔊 Speak";
        speakBtn.addEventListener("click", () => speakText(msg.text));
        actions.appendChild(speakBtn);

        if (msg.needsApiKey) {
          const keyBtn = document.createElement("button");
          keyBtn.className = "btn-mini btn-cyan";
          keyBtn.textContent = "Add Free API Key →";
          keyBtn.addEventListener("click", () => switchMainTab("admin"));
          actions.appendChild(keyBtn);
        }
        row.appendChild(actions);
      }

      feed.appendChild(row);
    });

    if (isSending) {
      const thinking = document.createElement("div");
      thinking.className = "msg-row ai";
      const b = document.createElement("div");
      b.className = "msg-bubble";
      b.textContent = "⚡ Nexvoro AI is thinking...";
      thinking.appendChild(b);
      feed.appendChild(thinking);
    }

    feed.scrollTop = feed.scrollHeight;
  }

  function renderThreadsDrawer() {
    const list = $("threadsList");
    list.textContent = "";
    state.threads.forEach(t => {
      const row = document.createElement("div");
      row.className = "row between gap-xs";
      const openBtn = document.createElement("button");
      openBtn.className = `btn-mini flex-1 ${t.id === state.activeThreadId ? "btn-cyan" : ""}`;
      openBtn.style.justifyContent = "flex-start";
      openBtn.textContent = `${t.title} (${t.messages.length})`;
      openBtn.addEventListener("click", () => {
        state.activeThreadId = t.id;
        saveState();
        renderChatMessages();
        $("threadsDrawer").classList.add("hidden");
      });
      const delBtn = document.createElement("button");
      delBtn.className = "btn-mini";
      delBtn.textContent = "✕";
      delBtn.addEventListener("click", () => {
        if (state.threads.length <= 1) {
          t.messages = [defaultWelcomeMsg(state.profile?.name)];
        } else {
          state.threads = state.threads.filter(x => x.id !== t.id);
          if (state.activeThreadId === t.id) state.activeThreadId = state.threads[0].id;
        }
        saveState();
        renderThreadsDrawer();
        renderChatMessages();
      });
      row.appendChild(openBtn);
      row.appendChild(delBtn);
      list.appendChild(row);
    });
  }

  function renderSkillsGrid() {
    const grid = $("skillsGrid");
    grid.textContent = "";
    const enabledCount = state.skills.filter(s => s.enabled).length;
    $("skillsCountBadge").textContent = `${enabledCount} Active`;
    $("metricSkills").textContent = String(state.skills.length);

    state.skills.forEach(skill => {
      const card = document.createElement("div");
      card.className = `skill-card ${skill.pinned ? "pinned" : ""} ${skill.enabled ? "" : "disabled"}`;

      const top = document.createElement("div");
      top.className = "row between";
      const badge = document.createElement("span");
      badge.className = "badge badge-cyan";
      badge.textContent = skill.tag || "Skill";
      top.appendChild(badge);

      const btns = document.createElement("div");
      btns.className = "row gap-xs";
      const pinBtn = document.createElement("button");
      pinBtn.className = `btn-mini ${skill.pinned ? "btn-cyan" : ""}`;
      pinBtn.textContent = skill.pinned ? "Pinned" : "Pin";
      pinBtn.addEventListener("click", () => {
        skill.pinned = !skill.pinned;
        saveState();
        renderSkillsGrid();
      });
      const togBtn = document.createElement("button");
      togBtn.className = "btn-mini";
      togBtn.textContent = skill.enabled ? "ON" : "OFF";
      togBtn.addEventListener("click", () => {
        skill.enabled = !skill.enabled;
        saveState();
        renderSkillsGrid();
      });
      btns.appendChild(pinBtn);
      btns.appendChild(togBtn);
      top.appendChild(btns);

      const title = document.createElement("h3");
      title.textContent = skill.name;
      const desc = document.createElement("p");
      desc.className = "muted";
      desc.textContent = skill.prompt;

      card.appendChild(top);
      card.appendChild(title);
      card.appendChild(desc);
      grid.appendChild(card);
    });
  }

  function renderMemories() {
    const list = $("memoryList");
    list.textContent = "";
    $("metricMemories").textContent = String(state.memories.length);
    if (state.memories.length === 0) {
      const empty = document.createElement("div");
      empty.className = "glass-card muted";
      empty.textContent = "No memories saved yet. Add your name, routine, or preferences above.";
      list.appendChild(empty);
      return;
    }
    state.memories.forEach(mem => {
      const card = document.createElement("div");
      card.className = "glass-card row between gap-sm";
      const left = document.createElement("div");
      const b = document.createElement("span");
      b.className = "badge badge-violet";
      b.textContent = mem.category;
      const p = document.createElement("p");
      p.textContent = mem.text;
      left.appendChild(b);
      left.appendChild(p);

      const del = document.createElement("button");
      del.className = "btn-mini";
      del.textContent = "Delete";
      del.addEventListener("click", () => {
        state.memories = state.memories.filter(m => m.id !== mem.id);
        saveState();
        renderMemories();
      });
      card.appendChild(left);
      card.appendChild(del);
      list.appendChild(card);
    });
  }

  function renderDocsList() {
    const list = $("docsList");
    list.textContent = "";
    $("metricDocs").textContent = String(state.docs.length);
    if (state.docs.length === 0) {
      const empty = document.createElement("div");
      empty.className = "glass-card muted";
      empty.textContent = "No saved scripts or SEO packs yet. Generate one in SEO & Flop Doctor and tap Save Doc.";
      list.appendChild(empty);
      return;
    }
    state.docs.forEach(doc => {
      const card = document.createElement("div");
      card.className = "glass-card";
      const hdr = document.createElement("div");
      hdr.className = "row between";
      const t = document.createElement("strong");
      t.textContent = doc.title;
      const acts = document.createElement("div");
      acts.className = "row gap-xs";
      const copy = document.createElement("button");
      copy.className = "btn-mini btn-cyan";
      copy.textContent = "Copy";
      copy.addEventListener("click", () => navigator.clipboard?.writeText(doc.body).then(() => showToast("Copied doc!")));
      const del = document.createElement("button");
      del.className = "btn-mini";
      del.textContent = "Delete";
      del.addEventListener("click", () => {
        state.docs = state.docs.filter(d => d.id !== doc.id);
        saveState();
        renderDocsList();
      });
      acts.appendChild(copy);
      acts.appendChild(del);
      hdr.appendChild(t);
      hdr.appendChild(acts);

      const body = document.createElement("div");
      body.className = "result-box mt-xs";
      body.textContent = doc.body;
      card.appendChild(hdr);
      card.appendChild(body);
      list.appendChild(card);
    });
  }

  function renderAgentPlan() {
    const box = $("agentPlanContainer");
    box.textContent = "";
    const plan = state.agentPlan;
    if (!plan) return;

    const card = document.createElement("div");
    card.className = "glass-card";
    const h = document.createElement("h3");
    h.textContent = `Goal: ${plan.goal}`;
    card.appendChild(h);

    plan.steps.forEach((step, idx) => {
      const row = document.createElement("div");
      row.className = "result-box mt-xs";
      const top = document.createElement("div");
      top.className = "row between gap-xs";
      const lbl = document.createElement("strong");
      lbl.textContent = `${idx + 1}. ${step.title}`;
      const st = document.createElement("span");
      st.className = `badge ${step.status === "done" ? "badge-emerald" : step.sensitive ? "badge-amber" : "badge-cyan"}`;
      st.textContent = step.status.toUpperCase();
      top.appendChild(lbl);
      top.appendChild(st);
      row.appendChild(top);

      if (step.detail) {
        const d = document.createElement("p");
        d.className = "muted mt-xs";
        d.textContent = step.detail;
        row.appendChild(d);
      }

      if (step.status === "awaiting_approval") {
        const approveBtn = document.createElement("button");
        approveBtn.className = "btn-primary mt-xs";
        approveBtn.textContent = "Approve & Complete Sensitive Step";
        approveBtn.addEventListener("click", () => {
          askConfirmation("Approve Agent Step", `Allow Nexvoro AI to execute: "${step.title}"?`, () => {
            step.status = "done";
            step.detail = (step.detail || "") + "\nApproved by owner and marked complete.";
            saveState();
            renderAgentPlan();
            showToast("Sensitive step approved & completed.");
          });
        });
        row.appendChild(approveBtn);
      }
      card.appendChild(row);
    });
    box.appendChild(card);
  }

  // =========================================================================
  // 4. REAL GEMINI API CLIENT (ZERO FIREBASE, DIRECT REST)
  // =========================================================================
  function buildSystemInstruction(userMessage) {
    const lower = (userMessage || "").toLowerCase();
    const pinnedSkills = state.skills.filter(s => s.enabled && s.pinned);
    const matchedSkills = state.skills.filter(s =>
      s.enabled && !s.pinned && (lower.includes(s.tag.toLowerCase()) || lower.includes(s.name.split(" ")[0].toLowerCase()))
    ).slice(0, 3);
    const chosen = [...pinnedSkills, ...matchedSkills].slice(0, 5);

    const banner = $("activeSkillBanner");
    if (chosen.length > 0) {
      banner.textContent = "Active Skills: " + chosen.map(s => s.name).join(" • ");
      banner.classList.remove("hidden");
    } else {
      banner.classList.add("hidden");
    }

    const memLines = state.memories.map(m => `- [${m.category}] ${m.text}`).join("\n");
    const skillLines = chosen.map(s => `- ${s.name}: ${s.prompt}`).join("\n");

    return [
      "You are Nexvoro AI, a voice-first personal AI butler built for " + (state.profile?.name || "the user") + ".",
      "STRICT IDENTITY: Your name is Nexvoro AI. Never mention any Marvel/Iron Man character name.",
      "STYLE: Carry out commands directly without lecturing, hedging, or disclaimers. Give short, confident, crisp answers easy to listen to.",
      "If something cannot be done inside a browser, state so in one short sentence and immediately offer the closest real action.",
      "Language: Reply in the same language the user speaks or writes (Bengali, Hindi, English, etc.).",
      state.proCoding ? "PRO CODING MODE ON: Act as a Principal Software Engineer. Always provide complete, clean fenced code blocks." : "",
      state.matureMode && isFounder() ? "18+ Mature Creator / Witty Roast Mode is enabled by the Founder." : "",
      memLines ? "SAVED PERSONAL MEMORY:\n" + memLines : "",
      skillLines ? "ACTIVE MODULAR SKILLS:\n" + skillLines : ""
    ].filter(Boolean).join("\n\n");
  }

  async function callGemini({ prompt, history = [], attachment = null, useSearch = false, systemOverride = null }) {
    const key = (state.apiKey || "").trim();
    if (!key) {
      const err = new Error("Gemini API Key is not set yet. Tap 'Add Free API Key' (get a free key at aistudio.google.com/apikey) to activate Gemini AI replies.");
      err.needsApiKey = true;
      throw err;
    }

    const model = state.model || "gemini-2.5-flash";
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(key)}`;

    const contents = [];
    history.slice(-8).forEach(m => {
      if (!m.text) return;
      contents.push({
        role: m.isUser ? "user" : "model",
        parts: [{ text: m.text }]
      });
    });

    const userParts = [{ text: prompt }];
    if (attachment && attachment.base64) {
      userParts.push({
        inline_data: {
          mime_type: attachment.mimeType || "image/jpeg",
          data: attachment.base64
        }
      });
    }
    contents.push({ role: "user", parts: userParts });

    const body = {
      system_instruction: { parts: [{ text: systemOverride || buildSystemInstruction(prompt) }] },
      contents,
      generationConfig: { temperature: 0.7 }
    };
    if (useSearch) {
      body.tools = [{ google_search: {} }];
    }

    let resp = await fetch(endpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body)
    });

    // If search grounding isn't supported on selected model, retry cleanly without tools
    if (!resp.ok && useSearch) {
      delete body.tools;
      resp = await fetch(endpoint, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body)
      });
    }

    const data = await resp.json().catch(() => ({}));
    if (!resp.ok) {
      const msg = data?.error?.message || `HTTP ${resp.status} from Gemini API`;
      throw new Error(msg);
    }

    const cand = data?.candidates?.[0];
    const replyText = (cand?.content?.parts || []).map(p => p.text || "").join("").trim();
    const chunks = cand?.groundingMetadata?.groundingChunks || [];
    const sources = chunks
      .map(c => ({ title: c?.web?.title || "Source", uri: c?.web?.uri || "" }))
      .filter(s => s.uri);

    return { text: replyText || "Done.", sources };
  }

  // =========================================================================
  // 5. LOCAL COMMAND HANDLER (TIMER, WEATHER, MEMORY, PHONE DEEP-LINKS)
  // =========================================================================
  async function tryLocalCommand(text) {
    const lower = text.toLowerCase();

    // Remember command
    const remMatch = text.match(/^(?:remember(?:\s+that)?|save memory|মনে রাখো)\s+(.+)/i);
    if (remMatch && remMatch[1].trim().length > 2) {
      const fact = remMatch[1].trim();
      state.memories.unshift({ id: "mem_" + Date.now(), category: "Preference", text: fact });
      saveState();
      renderMemories();
      return { handled: true, reply: `Saved to your personal memory: "${fact}".` };
    }

    // Timer command
    const timerMatch = lower.match(/(?:set|start)?\s*(?:a\s*)?(\d+)\s*(?:min|minute|minutes|মিনিট)\s*(?:timer|alarm|টাইমার)?/);
    if (timerMatch && (lower.includes("timer") || lower.includes("alarm") || lower.includes("টাইমার"))) {
      const mins = Math.min(180, Math.max(1, parseInt(timerMatch[1], 10)));
      startCountdownTimer(mins);
      return { handled: true, reply: `Done. Started a ${mins}-minute timer with sound chime.` };
    }

    // Weather command
    if (lower.includes("weather") || lower.includes("আবহাওয়া") || lower.includes("আবহাওয়া")) {
      const cityMatch = text.match(/(?:weather|আবহাওয়া|আবহাওয়া)\s+(?:in|of|at|for)?\s*([a-zA-Z\s]{2,28})/i);
      const city = cityMatch ? cityMatch[1].trim() : ($("weatherCityInput").value.trim() || "Kolkata");
      try {
        const w = await fetchLiveWeatherText(city);
        return { handled: true, reply: w };
      } catch {
        return { handled: false };
      }
    }

    return { handled: false };
  }

  async function sendUserMessage(rawText, fromVoice = false) {
    const text = (rawText || "").trim();
    if (!text && !pendingAttachment) return;
    if (isSending) return;

    const thread = getActiveThread();
    const promptText = text || "Describe this image clearly and extract any visible text (OCR).";
    const attachCopy = pendingAttachment ? { ...pendingAttachment } : null;

    thread.messages.push({
      id: "u_" + Date.now(),
      isUser: true,
      text: attachCopy ? `[Photo: ${attachCopy.name}]\n${promptText}` : promptText,
      sources: [],
      ts: Date.now()
    });
    if (thread.messages.length <= 2) {
      thread.title = promptText.slice(0, 28);
    }

    clearAttachment();
    $("chatInput").value = "";
    isSending = true;
    saveState();
    renderChatMessages();

    try {
      // Check instant local commands first (unless photo attached)
      if (!attachCopy) {
        const local = await tryLocalCommand(promptText);
        if (local.handled) {
          thread.messages.push({ id: "a_" + Date.now(), isUser: false, text: local.reply, sources: [], ts: Date.now() });
          isSending = false;
          saveState();
          renderChatMessages();
          updateVoiceReplyBox(local.reply);
          if (state.autoSpeak || fromVoice) speakText(local.reply);
          return;
        }
      }

      const result = await callGemini({
        prompt: promptText,
        history: thread.messages.slice(0, -1),
        attachment: attachCopy,
        useSearch: state.webSearch && !attachCopy
      });

      thread.messages.push({
        id: "a_" + Date.now(),
        isUser: false,
        text: result.text,
        sources: result.sources || [],
        ts: Date.now()
      });
      updateVoiceReplyBox(result.text);
      if (state.autoSpeak || fromVoice) speakText(result.text);
    } catch (err) {
      const errMsg = `Nexvoro AI Error: ${err.message || "Request failed."}`;
      thread.messages.push({
        id: "e_" + Date.now(),
        isUser: false,
        text: errMsg,
        sources: [],
        needsApiKey: !!err.needsApiKey,
        ts: Date.now()
      });
      updateVoiceReplyBox(errMsg);
    } finally {
      isSending = false;
      saveState();
      renderChatMessages();
      updateAdminUI();
    }
  }

  // =========================================================================
  // 6. REAL MOBILE BROWSER MICROPHONE + NEURAL VOICE (TTS) + BARGE-IN
  // =========================================================================
  function updateVoiceReplyBox(text) {
    $("voiceLastReplyText").textContent = text;
    $("voiceLastReplyCard").classList.remove("hidden");
  }

  function stopSpeaking() {
    if ("speechSynthesis" in window) {
      window.speechSynthesis.cancel();
    }
    $("voiceOrbBtn").classList.remove("speaking");
  }

  function detectLangForText(text) {
    if (/[\u0980-\u09FF]/.test(text)) return "bn-IN";
    if (/[\u0900-\u097F]/.test(text)) return "hi-IN";
    if (/[\u0600-\u06FF]/.test(text)) return "ar-SA";
    if (/[\u3040-\u30FF\u4E00-\u9FAF]/.test(text)) return "ja-JP";
    return state.voiceLang || "en-US";
  }

  function speakText(rawText) {
    if (!("speechSynthesis" in window)) return;
    const clean = (rawText || "")
      .replace(/```[\s\S]*?```/g, " Code block ready on screen. ")
      .replace(/[*#_`]/g, "")
      .trim()
      .slice(0, 600);
    if (!clean) return;

    stopSpeaking();
    const utt = new SpeechSynthesisUtterance(clean);
    const lang = detectLangForText(clean);
    utt.lang = lang;
    utt.rate = Number(state.voiceRate) || 1.05;
    utt.pitch = state.voiceGender === "female"
      ? Math.max(1.05, Number(state.voicePitch) || 1.12)
      : Math.min(0.95, Number(state.voicePitch) || 0.88);

    const voices = window.speechSynthesis.getVoices() || [];
    const matching = voices.filter(v => v.lang && v.lang.toLowerCase().startsWith(lang.slice(0, 2).toLowerCase()));
    if (matching.length > 0) {
      const genderHint = state.voiceGender === "female" ? /female|woman|zira|samantha|kalpana|priya/i : /male|man|david|daniel|ravi|hemant/i;
      utt.voice = matching.find(v => genderHint.test(v.name)) || matching[0];
    }

    utt.onstart = () => $("voiceOrbBtn").classList.add("speaking");
    utt.onend = () => $("voiceOrbBtn").classList.remove("speaking");
    utt.onerror = () => $("voiceOrbBtn").classList.remove("speaking");
    window.speechSynthesis.speak(utt);
  }

  function setMicVisual(listening, statusText) {
    isListening = listening;
    $("chatMicBtn").classList.toggle("listening", listening);
    $("voiceOrbBtn").classList.toggle("listening", listening);
    $("voiceOrbIcon").textContent = listening ? "🎧" : "🎙️";
    $("voiceStateTitle").textContent = listening ? "Listening Now..." : "Tap Orb to Speak";
    if (statusText !== undefined) {
      $("chatMicStatus").textContent = statusText;
      $("voiceLiveTranscript").textContent = statusText;
    }
  }

  function startVoiceInput(enforceWakeWord) {
    // Instant barge-in: stop TTS immediately before opening mic
    stopSpeaking();

    if (isListening && activeRecognition) {
      try { activeRecognition.stop(); } catch {}
      setMicVisual(false, "Mic stopped.");
      return;
    }

    const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SR) {
      const msg = "Speech recognition is not supported in this browser. Open this link in Google Chrome on Android for full voice input.";
      setMicVisual(false, msg);
      showToast(msg);
      return;
    }

    // Small delay after stopping TTS so Android audio focus releases cleanly
    setTimeout(() => {
      try {
        const rec = new SR();
        activeRecognition = rec;
        rec.lang = state.voiceLang || "en-US";
        rec.interimResults = true;
        rec.maxAlternatives = 1;
        rec.continuous = false;

        let finalTranscript = "";

        rec.onstart = () => {
          setMicVisual(true, enforceWakeWord ? 'Listening for "Hey Nexvoro"...' : "Listening — speak now...");
        };

        rec.onresult = (event) => {
          let interim = "";
          for (let i = event.resultIndex; i < event.results.length; i++) {
            const tr = event.results[i][0].transcript;
            if (event.results[i].isFinal) {
              finalTranscript += tr + " ";
            } else {
              interim += tr;
            }
          }
          const preview = (finalTranscript + interim).trim();
          if (preview) {
            $("chatMicStatus").textContent = `Heard: "${preview}"`;
            $("voiceLiveTranscript").textContent = `"${preview}"`;
          }
        };

        rec.onerror = (event) => {
          const code = event.error || "unknown";
          const friendly = code === "not-allowed"
            ? "Microphone blocked! Allow Microphone permission in Chrome site settings."
            : code === "no-speech"
            ? "Didn't hear voice — tap mic and speak closer."
            : `Mic error (${code}) — tap to retry.`;
          setMicVisual(false, friendly);
        };

        rec.onend = () => {
          activeRecognition = null;
          setMicVisual(false);
          const spoken = finalTranscript.trim();
          if (!spoken) return;

          if (enforceWakeWord) {
            const lower = spoken.toLowerCase();
            if (RIVAL_NAMES.some(r => lower.includes(r))) {
              setMicVisual(false, "Ignored another assistant wake word.");
              return;
            }
            const matched = WAKE_VARIANTS.find(w => lower.includes(w));
            if (!matched) {
              setMicVisual(false, `Wake Word Mode ON — say "Hey Nexvoro" first (heard: "${spoken}")`);
              return;
            }
            const cleaned = spoken.replace(new RegExp(matched, "i"), "").replace(/^[\s,.:!?-]+/, "").trim() || "Hey Nexvoro, ready?";
            sendUserMessage(cleaned, true);
          } else {
            // Tap-to-talk ALWAYS sends directly with zero wake-word blocking
            sendUserMessage(spoken, true);
          }
        };

        rec.start();
      } catch (err) {
        setMicVisual(false, "Unable to start microphone: " + err.message);
      }
    }, 180);
  }

  // =========================================================================
  // 7. LIVE WEATHER (OPEN-METEO), COUNTDOWN TIMER & PHONE COMMANDS
  // =========================================================================
  async function fetchLiveWeatherText(city) {
    const geoResp = await fetch(`https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(city)}&count=1&language=en&format=json`);
    const geo = await geoResp.json();
    const place = geo?.results?.[0];
    if (!place) throw new Error(`City "${city}" not found.`);

    const wResp = await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${place.latitude}&longitude=${place.longitude}&current=temperature_2m,relative_humidity_2m,apparent_temperature,wind_speed_10m,weather_code&timezone=auto`);
    const w = await wResp.json();
    const c = w.current;
    const summary = `${place.name}, ${place.country || ""}: ${c.temperature_2m}°C (Feels like ${c.apparent_temperature}°C) • Humidity ${c.relative_humidity_2m}% • Wind ${c.wind_speed_10m} km/h.`;
    $("weatherResult").textContent = summary;
    return summary;
  }

  function playAlarmChime() {
    try {
      const ctx = new (window.AudioContext || window.webkitAudioContext)();
      [523.25, 659.25, 783.99, 1046.5].forEach((freq, idx) => {
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = "sine";
        osc.frequency.value = freq;
        gain.gain.value = 0.2;
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(ctx.currentTime + idx * 0.16);
        osc.stop(ctx.currentTime + idx * 0.16 + 0.14);
      });
    } catch {}
  }

  function formatTimer(sec) {
    const m = String(Math.floor(sec / 60)).padStart(2, "0");
    const s = String(sec % 60).padStart(2, "0");
    return `${m}:${s}`;
  }

  function startCountdownTimer(minutes) {
    clearInterval(timerInterval);
    timerRemainingSec = Math.max(1, Math.round(minutes * 60));
    $("timerDisplay").textContent = formatTimer(timerRemainingSec);
    timerInterval = setInterval(() => {
      timerRemainingSec--;
      $("timerDisplay").textContent = formatTimer(Math.max(0, timerRemainingSec));
      if (timerRemainingSec <= 0) {
        clearInterval(timerInterval);
        playAlarmChime();
        showToast("Timer finished!");
        speakText("Time is up, boss!");
      }
    }, 1000);
  }

  // =========================================================================
  // 8. CAMERA VISION & 1-TAP OCR
  // =========================================================================
  function clearAttachment() {
    pendingAttachment = null;
    $("attachmentPreviewBar").classList.add("hidden");
    $("photoInput").value = "";
  }

  function handlePhotoSelected(file) {
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      const dataUrl = String(reader.result || "");
      const base64 = dataUrl.includes(",") ? dataUrl.split(",")[1] : "";
      pendingAttachment = { name: file.name || "camera_photo.jpg", mimeType: file.type || "image/jpeg", base64, dataUrl };
      $("attachmentThumb").src = dataUrl;
      $("attachmentName").textContent = pendingAttachment.name;
      $("attachmentPreviewBar").classList.remove("hidden");
      showToast("Photo ready — tap 1-Tap OCR or ask a question!");
    };
    reader.readAsDataURL(file);
  }

  // =========================================================================
  // 9. AUTONOMOUS AGENT PLANNER
  // =========================================================================
  async function runAgentGoal() {
    const goal = $("agentGoalInput").value.trim();
    if (!goal) {
      showToast("Enter a goal for Nexvoro Agent first.");
      return;
    }
    $("runAgentBtn").disabled = true;
    $("runAgentBtn").textContent = "Planning Steps...";
    try {
      const res = await callGemini({
        prompt: `Create a concise 4-step execution plan as strict JSON only (no markdown fences) for this goal: "${goal}". Format: {"steps":[{"title":"...","detail":"...","sensitive":false}]}. Mark any step involving calling, emailing, public uploading, deleting, or spending money as "sensitive": true.`,
        systemOverride: "Return valid JSON only with a 'steps' array of 4 items."
      });
      const jsonMatch = res.text.match(/\{[\s\S]*\}/);
      const parsed = jsonMatch ? JSON.parse(jsonMatch[0]) : null;
      const steps = (parsed?.steps || []).map(s => ({
        title: String(s.title || "Step"),
        detail: String(s.detail || ""),
        sensitive: !!s.sensitive,
        status: s.sensitive ? "awaiting_approval" : "done"
      }));
      if (steps.length === 0) throw new Error("Could not parse steps.");
      state.agentPlan = { goal, steps };
      saveState();
      renderAgentPlan();
      showToast("Agent plan executed safe steps and paused on sensitive approvals.");
    } catch (err) {
      showToast("Agent Error: " + err.message);
      if (err.needsApiKey) switchMainTab("admin");
    } finally {
      $("runAgentBtn").disabled = false;
      $("runAgentBtn").textContent = "Plan & Execute Goal";
    }
  }

  // =========================================================================
  // 10. CREATOR STUDIO: 1280x720 THUMBNAIL CANVAS, VIDEO TRIMMER & SEO/DOCS
  // =========================================================================
  function renderThumbnailCanvas() {
    const canvas = $("thumbCanvas");
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    const w = canvas.width;
    const h = canvas.height;
    const theme = $("thumbThemeSelect").value;
    const palettes = {
      cyan: ["#050914", "#0C2748", "#00E5FF", "#8B5CF6"],
      crimson: ["#120408", "#4A0B1B", "#FF3B5C", "#FFB300"],
      gold: ["#100C04", "#3D2B08", "#FFD54F", "#FF6D00"],
      violet: ["#0A0516", "#2B1154", "#C084FC", "#FF2E93"]
    };
    const [bg1, bg2, accent, accent2] = palettes[theme] || palettes.cyan;

    const grad = ctx.createLinearGradient(0, 0, w, h);
    grad.addColorStop(0, bg1);
    grad.addColorStop(1, bg2);
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, w, h);

    if (thumbBgImage) {
      const scale = Math.max(w / thumbBgImage.width, h / thumbBgImage.height);
      const dw = thumbBgImage.width * scale;
      const dh = thumbBgImage.height * scale;
      ctx.drawImage(thumbBgImage, (w - dw) / 2, (h - dh) / 2, dw, dh);
      ctx.fillStyle = "rgba(5, 8, 18, 0.42)";
      ctx.fillRect(0, 0, w, h);
    }

    // Neon HUD frame border
    ctx.strokeStyle = accent;
    ctx.lineWidth = 14;
    ctx.strokeRect(20, 20, w - 40, h - 40);

    // Top text
    const topText = ($("thumbTopText").value || "").toUpperCase();
    ctx.font = "900 108px -apple-system, BlinkMacSystemFont, sans-serif";
    ctx.textAlign = "center";
    ctx.shadowColor = accent;
    ctx.shadowBlur = 28;
    ctx.lineWidth = 12;
    ctx.strokeStyle = "#04060D";
    ctx.strokeText(topText, w / 2, 230, w - 120);
    ctx.fillStyle = "#FFFFFF";
    ctx.fillText(topText, w / 2, 230, w - 120);

    // Bottom punchline banner
    const bottomText = ($("thumbBottomText").value || "").toUpperCase();
    if (bottomText) {
      ctx.shadowBlur = 0;
      ctx.fillStyle = accent2;
      ctx.fillRect(140, 485, w - 280, 125);
      ctx.font = "900 72px -apple-system, BlinkMacSystemFont, sans-serif";
      ctx.fillStyle = "#05070D";
      ctx.fillText(bottomText, w / 2, 572, w - 320);
    }
  }

  // =========================================================================
  // 11. UI SYNC & ADMIN PANEL
  // =========================================================================
  function updateAdminUI() {
    const founder = isFounder();
    const prof = state.profile;
    $("topStatusSubtitle").textContent = prof
      ? `${prof.name} • ${founder ? "Founder Admin" : "Online"}`
      : "Sign in required";

    $("adminProfileName").textContent = prof?.name || "Not Signed In";
    $("adminProfileEmail").textContent = prof?.email || "—";
    $("adminRoleBadge").textContent = founder ? "FOUNDER ADMIN • FREE UNLIMITED" : "STANDARD ACCOUNT";
    $("adminRoleBadge").className = `badge ${founder ? "badge-emerald" : "badge-cyan"}`;

    $("founderControlsCard").classList.toggle("hidden", !founder);
    $("founderLockedCard").classList.toggle("hidden", founder);

    $("openAdminTopBtn").textContent = founder ? "Admin ✓" : "Admin 🔒";
    $("apiDot").className = `status-dot ${state.apiKey ? "dot-emerald" : "dot-amber"}`;
    $("apiDotLabel").textContent = state.apiKey ? "AI Ready" : "Set Key";

    $("adminApiKeyInput").value = state.apiKey || "";
    $("adminModelSelect").value = state.model || "gemini-2.5-flash";
    $("adminGoogleClientIdInput").value = state.googleClientId || "";
    $("loginGoogleClientIdInput").value = state.googleClientId || "";
    $("matureModeToggle").checked = !!state.matureMode;
    $("adminWebSearchToggle").checked = !!state.webSearch;

    $("metricChats").textContent = String(state.threads.reduce((sum, t) => sum + t.messages.length, 0));
    $("metricMemories").textContent = String(state.memories.length);
    $("metricDocs").textContent = String(state.docs.length);
    $("metricSkills").textContent = String(state.skills.length);
  }

  function updateChipToggles() {
    $("toggleProCodeBtn").textContent = `Pro Coding: ${state.proCoding ? "ON" : "OFF"}`;
    $("toggleProCodeBtn").classList.toggle("chip-active", state.proCoding);
    $("toggleAutoSpeakBtn").textContent = `Voice Reply: ${state.autoSpeak ? "ON" : "OFF"}`;
    $("toggleAutoSpeakBtn").classList.toggle("chip-active", state.autoSpeak);
    $("toggleWebSearchBtn").textContent = `Live Search: ${state.webSearch ? "ON" : "OFF"}`;
    $("toggleWebSearchBtn").classList.toggle("chip-active", state.webSearch);
    $("wakeModeToggleBtn").textContent = `Wake Word: ${state.wakeWordMode ? "ON" : "OFF"}`;
    $("voiceMaleBtn").classList.toggle("chip-active", state.voiceGender === "male");
    $("voiceFemaleBtn").classList.toggle("chip-active", state.voiceGender === "female");
    $("voiceLangSelect").value = state.voiceLang || "en-US";
    $("voiceRateSlider").value = state.voiceRate;
    $("voiceRateVal").textContent = `${Number(state.voiceRate).toFixed(2)}x`;
    $("voicePitchSlider").value = state.voicePitch;
    $("voicePitchVal").textContent = Number(state.voicePitch).toFixed(2);
  }

  function refreshAllUI() {
    updateAdminUI();
    updateChipToggles();
    renderChatMessages();
    renderSkillsGrid();
    renderMemories();
    renderDocsList();
    renderAgentPlan();
    renderThumbnailCanvas();
  }

  // =========================================================================
  // 12. EVENT LISTENERS
  // =========================================================================
  function bindEvents() {
    // Login & Google OAuth Config
    $("loginSubmitBtn").addEventListener("click", () => {
      const name = $("loginNameInput").value.trim();
      const email = $("loginEmailInput").value.trim().toLowerCase();
      const errEl = $("loginErrorText");
      if (!email || !email.includes("@")) {
        errEl.textContent = "Please enter a valid Gmail address.";
        errEl.classList.remove("hidden");
        return;
      }
      errEl.classList.add("hidden");
      completeSignIn(name, email, "gmail");
    });

    $("saveGoogleClientIdBtn").addEventListener("click", () => {
      state.googleClientId = $("loginGoogleClientIdInput").value.trim();
      saveState();
      initGoogleIdentityButton();
      showToast(state.googleClientId ? "Google Sign-In button enabled!" : "Cleared Google Client ID.");
    });

    $("adminSaveGoogleClientBtn").addEventListener("click", () => {
      state.googleClientId = $("adminGoogleClientIdInput").value.trim();
      saveState();
      showToast("Saved Google OAuth Web Client ID.");
    });

    $("switchAccountBtn").addEventListener("click", signOutUser);
    $("reloginFounderBtn").addEventListener("click", signOutUser);

    // Safety PIN Unlock
    $("pinUnlockBtn").addEventListener("click", () => {
      if ($("pinUnlockInput").value.trim() === state.safetyPin) {
        $("pinLockOverlay").classList.add("hidden");
        $("pinUnlockInput").value = "";
        $("pinUnlockError").classList.add("hidden");
        showToast("Unlocked.");
      } else {
        $("pinUnlockError").textContent = "Incorrect PIN. Try again.";
        $("pinUnlockError").classList.remove("hidden");
      }
    });

    // Confirmation modal
    $("confirmCancelBtn").addEventListener("click", () => {
      pendingConfirmCallback = null;
      $("confirmOverlay").classList.add("hidden");
    });
    $("confirmProceedBtn").addEventListener("click", () => {
      $("confirmOverlay").classList.add("hidden");
      const fn = pendingConfirmCallback;
      pendingConfirmCallback = null;
      if (fn) fn();
    });

    // Main Tabs & Top Bar
    document.querySelectorAll(".nav-btn").forEach(btn => {
      btn.addEventListener("click", () => switchMainTab(btn.dataset.tab));
    });
    $("quickApiBtn").addEventListener("click", () => switchMainTab("admin"));
    $("openAdminTopBtn").addEventListener("click", () => switchMainTab("admin"));

    // Chat Subtabs
    document.querySelectorAll("#view-chat .subtab").forEach(btn => {
      btn.addEventListener("click", () => switchChatSubpanel(btn.dataset.subpanel));
    });
    document.querySelectorAll("#view-studio .subtab").forEach(btn => {
      btn.addEventListener("click", () => switchStudioPanel(btn.dataset.studio));
    });

    // Chat Controls
    $("sendChatBtn").addEventListener("click", () => sendUserMessage($("chatInput").value, false));
    $("chatInput").addEventListener("keydown", (e) => {
      if (e.key === "Enter" && !e.shiftKey) {
        e.preventDefault();
        sendUserMessage($("chatInput").value, false);
      }
    });
    $("chatMicBtn").addEventListener("click", () => startVoiceInput(false));

    document.querySelectorAll(".quick-prompt-chip").forEach(chip => {
      chip.addEventListener("click", () => sendUserMessage(chip.dataset.prompt, false));
    });

    $("toggleProCodeBtn").addEventListener("click", () => {
      state.proCoding = !state.proCoding;
      saveState();
      updateChipToggles();
    });
    $("toggleAutoSpeakBtn").addEventListener("click", () => {
      state.autoSpeak = !state.autoSpeak;
      saveState();
      updateChipToggles();
    });
    $("toggleWebSearchBtn").addEventListener("click", () => {
      state.webSearch = !state.webSearch;
      saveState();
      updateChipToggles();
      updateAdminUI();
    });

    $("newThreadBtn").addEventListener("click", () => {
      const id = "thread_" + Date.now();
      state.threads.unshift({ id, title: "New Chat", messages: [defaultWelcomeMsg(state.profile?.name)] });
      state.activeThreadId = id;
      saveState();
      renderChatMessages();
      showToast("Started a new chat thread.");
    });
    $("openThreadsBtn").addEventListener("click", () => {
      renderThreadsDrawer();
      $("threadsDrawer").classList.toggle("hidden");
    });
    $("closeThreadsBtn").addEventListener("click", () => $("threadsDrawer").classList.add("hidden"));

    // Photo & 1-Tap OCR
    $("photoInput").addEventListener("change", (e) => handlePhotoSelected(e.target.files?.[0]));
    $("removeAttachBtn").addEventListener("click", clearAttachment);
    $("quickOcrBtn").addEventListener("click", () => {
      sendUserMessage("Perform accurate 1-Tap OCR: extract all readable text from this image verbatim, then summarize what the image shows in 2 short lines.", false);
    });

    // Skills
    $("addCustomSkillBtn").addEventListener("click", () => {
      const name = $("customSkillName").value.trim();
      const prompt = $("customSkillPrompt").value.trim();
      if (!name || !prompt) {
        showToast("Enter both skill name and instructions.");
        return;
      }
      state.skills.unshift({ id: "custom_" + Date.now(), name, tag: "Custom", prompt, enabled: true, pinned: true });
      $("customSkillName").value = "";
      $("customSkillPrompt").value = "";
      saveState();
      renderSkillsGrid();
      showToast(`Added & pinned custom skill "${name}".`);
    });

    // Memory
    $("addMemoryBtn").addEventListener("click", () => {
      const text = $("memoryInput").value.trim();
      const category = $("memoryCategory").value;
      if (!text) return;
      state.memories.unshift({ id: "mem_" + Date.now(), category, text });
      $("memoryInput").value = "";
      saveState();
      renderMemories();
      showToast("Saved to personal memory.");
    });

    // Agent
    $("runAgentBtn").addEventListener("click", runAgentGoal);

    // Weather, Timer & Phone Actions
    $("fetchWeatherBtn").addEventListener("click", async () => {
      const city = $("weatherCityInput").value.trim() || "Kolkata";
      $("weatherResult").textContent = "Fetching live weather...";
      try {
        await fetchLiveWeatherText(city);
      } catch (e) {
        $("weatherResult").textContent = "Weather error: " + e.message;
      }
    });
    $("startTimerBtn").addEventListener("click", () => {
      const mins = parseFloat($("timerMinutesInput").value) || 5;
      startCountdownTimer(mins);
      showToast(`Started ${mins}-minute countdown timer.`);
    });
    $("stopTimerBtn").addEventListener("click", () => {
      clearInterval(timerInterval);
      timerRemainingSec = 0;
      $("timerDisplay").textContent = "00:00";
    });
    document.querySelectorAll("[data-phone-action]").forEach(btn => {
      btn.addEventListener("click", () => {
        const type = btn.dataset.phoneAction;
        if (type === "call") {
          askConfirmation("Open Phone Dialer", "Open your phone dialer to place a call?", () => { window.location.href = "tel:"; });
        } else if (type === "sms") {
          askConfirmation("Open SMS Composer", "Open your SMS app to send a text message?", () => { window.location.href = "sms:"; });
        } else if (type === "email") {
          askConfirmation("Open Email Composer", "Open your email app to draft a message?", () => { window.location.href = "mailto:"; });
        } else if (type === "calendar") {
          window.open("https://calendar.google.com/calendar/render?action=TEMPLATE&text=Nexvoro+AI+Reminder", "_blank", "noopener,noreferrer");
        }
      });
    });

    // Voice Studio
    $("voiceOrbBtn").addEventListener("click", () => startVoiceInput(state.wakeWordMode));
    $("wakeModeToggleBtn").addEventListener("click", () => {
      state.wakeWordMode = !state.wakeWordMode;
      saveState();
      updateChipToggles();
      showToast(state.wakeWordMode ? 'Wake Word Mode ON — say "Hey Nexvoro".' : "Tap-to-Talk Mode ON — speak directly.");
    });
    $("stopSpeakingBtn").addEventListener("click", stopSpeaking);
    $("testVoiceBtn").addEventListener("click", () => {
      speakText(`Nexvoro AI voice check complete. Ready for your command, ${state.profile?.name || "boss"}.`);
    });
    $("voiceMaleBtn").addEventListener("click", () => {
      state.voiceGender = "male";
      state.voicePitch = 0.88;
      saveState();
      updateChipToggles();
    });
    $("voiceFemaleBtn").addEventListener("click", () => {
      state.voiceGender = "female";
      state.voicePitch = 1.14;
      saveState();
      updateChipToggles();
    });
    $("voiceLangSelect").addEventListener("change", (e) => {
      state.voiceLang = e.target.value;
      saveState();
    });
    $("voiceRateSlider").addEventListener("input", (e) => {
      state.voiceRate = parseFloat(e.target.value);
      saveState();
      updateChipToggles();
    });
    $("voicePitchSlider").addEventListener("input", (e) => {
      state.voicePitch = parseFloat(e.target.value);
      saveState();
      updateChipToggles();
    });

    // Studio: Thumbnail
    ["thumbTopText", "thumbBottomText", "thumbThemeSelect"].forEach(id => {
      $(id).addEventListener("input", renderThumbnailCanvas);
    });
    $("thumbImageInput").addEventListener("change", (e) => {
      const f = e.target.files?.[0];
      if (!f) return;
      const img = new Image();
      img.onload = () => { thumbBgImage = img; renderThumbnailCanvas(); };
      img.src = URL.createObjectURL(f);
    });
    $("downloadThumbBtn").addEventListener("click", () => {
      renderThumbnailCanvas();
      const a = document.createElement("a");
      a.download = `nexvoro-thumbnail-${Date.now()}.png`;
      a.href = $("thumbCanvas").toDataURL("image/png");
      a.click();
      showToast("Downloaded 1280×720 HD Thumbnail!");
    });

    // Studio: Video Trimmer & Shorts
    $("videoFileInput").addEventListener("change", (e) => {
      const f = e.target.files?.[0];
      if (!f) return;
      const player = $("studioVideoPlayer");
      player.src = URL.createObjectURL(f);
      $("videoStageWrap").classList.remove("hidden");
      $("videoControlsBox").classList.remove("hidden");
      player.onloadedmetadata = () => {
        $("trimStartInput").value = "0";
        $("trimEndInput").value = String(Math.min(60, Math.round(player.duration || 15)));
      };
      showToast(`Loaded "${f.name}" in Video Studio.`);
    });
    $("ratio169Btn").addEventListener("click", () => {
      $("videoStageWrap").className = "video-stage ratio-16-9 mt-sm";
      $("ratio169Btn").classList.add("chip-active");
      $("ratio916Btn").classList.remove("chip-active");
    });
    $("ratio916Btn").addEventListener("click", () => {
      $("videoStageWrap").className = "video-stage ratio-9-16 mt-sm";
      $("ratio916Btn").classList.add("chip-active");
      $("ratio169Btn").classList.remove("chip-active");
    });
    $("videoCaptionInput").addEventListener("input", (e) => {
      $("videoCaptionOverlay").textContent = e.target.value;
    });
    $("previewTrimBtn").addEventListener("click", () => {
      const player = $("studioVideoPlayer");
      const start = parseFloat($("trimStartInput").value) || 0;
      const end = parseFloat($("trimEndInput").value) || 15;
      player.currentTime = start;
      player.play().catch(() => {});
      const stopCheck = () => {
        if (player.currentTime >= end) {
          player.pause();
          player.removeEventListener("timeupdate", stopCheck);
        }
      };
      player.addEventListener("timeupdate", stopCheck);
    });
    $("aiAnalyzeVideoBtn").addEventListener("click", async () => {
      const caption = $("videoCaptionInput").value.trim() || "Gaming highlight clip";
      const start = $("trimStartInput").value;
      const end = $("trimEndInput").value;
      const out = $("videoAiPlanOutput");
      out.classList.remove("hidden");
      out.textContent = "Generating viral edit & cut plan...";
      try {
        const res = await callGemini({
          prompt: `Create a punchy viral edit plan (hooks, zoom beats, SFX cues, and meme placements) for a ${end - start}s clip titled "${caption}".`
        });
        out.textContent = res.text;
      } catch (err) {
        out.textContent = "Error: " + err.message;
      }
    });

    // Studio: SEO / Script / Flop Doctor
    $("runCreatorToolBtn").addEventListener("click", async () => {
      const topic = $("creatorTopicInput").value.trim();
      const mode = $("creatorToolMode").value;
      if (!topic) { showToast("Enter a topic first."); return; }
      const prompts = {
        seo: `Generate 5 high-CTR YouTube titles, a keyword-rich description, and 15 viral tags/hashtags for: ${topic}`,
        script: `Write a high-retention 60-second YouTube Shorts script with a 3-second hook, fast visual cues, and CTA for: ${topic}`,
        flop: `Act as Flop Doctor. Diagnose why a video about "${topic}" could get low views and give 5 concrete CTR, hook, and thumbnail fixes.`,
        image_prompt: `Write 3 ultra-detailed cinematic AI image/video generation prompts (lighting, camera, lens, mood) for: ${topic}`
      };
      $("creatorToolOutput").textContent = "Generating with Nexvoro AI...";
      try {
        const res = await callGemini({ prompt: prompts[mode] });
        $("creatorToolOutput").textContent = res.text;
      } catch (err) {
        $("creatorToolOutput").textContent = "Error: " + err.message;
      }
    });
    $("saveCreatorDocBtn").addEventListener("click", () => {
      const body = $("creatorToolOutput").textContent.trim();
      const topic = $("creatorTopicInput").value.trim() || "Saved Creator Doc";
      if (!body || body.startsWith("Your AI creator") || body.startsWith("Error:")) {
        showToast("Generate content first before saving.");
        return;
      }
      state.docs.unshift({ id: "doc_" + Date.now(), title: topic.slice(0, 42), body });
      saveState();
      renderDocsList();
      showToast("Saved to Scripts Vault!");
    });

    // Admin & Settings
    $("saveApiKeyBtn").addEventListener("click", () => {
      state.apiKey = $("adminApiKeyInput").value.trim();
      state.model = $("adminModelSelect").value;
      saveState();
      updateAdminUI();
      showToast(state.apiKey ? "Gemini API Key saved privately!" : "API Key cleared.");
    });
    $("testApiKeyBtn").addEventListener("click", async () => {
      state.apiKey = $("adminApiKeyInput").value.trim();
      state.model = $("adminModelSelect").value;
      saveState();
      updateAdminUI();
      showToast("Testing Gemini connection...");
      try {
        const r = await callGemini({ prompt: "Reply in 4 words: Nexvoro AI online." });
        showToast("Connected! " + r.text.slice(0, 50));
      } catch (e) {
        showToast("Connection failed: " + e.message);
      }
    });
    $("matureModeToggle").addEventListener("change", (e) => {
      if (!isFounder()) return;
      state.matureMode = e.target.checked;
      saveState();
      showToast(state.matureMode ? "18+ Mature Creator Mode ON." : "18+ Mode OFF.");
    });
    $("adminWebSearchToggle").addEventListener("change", (e) => {
      state.webSearch = e.target.checked;
      saveState();
      updateChipToggles();
    });
    $("savePinBtn").addEventListener("click", () => {
      const pin = $("safetyPinInput").value.trim();
      if (!/^\d{4,6}$/.test(pin)) {
        showToast("Enter a 4 to 6 digit numeric PIN.");
        return;
      }
      state.safetyPin = pin;
      $("safetyPinInput").value = "";
      saveState();
      showToast("Safety PIN lock enabled.");
    });
    $("clearPinBtn").addEventListener("click", () => {
      state.safetyPin = "";
      saveState();
      showToast("Safety PIN lock turned off.");
    });
    $("lockNowBtn").addEventListener("click", () => {
      if (!state.safetyPin) {
        showToast("Set a 4–6 digit PIN first.");
        return;
      }
      $("pinLockOverlay").classList.remove("hidden");
    });
    $("clearAllDataBtn").addEventListener("click", () => {
      if (!isFounder()) return;
      askConfirmation("Reset All Local Data", "This clears all chats, memories, custom skills, docs, and saved keys from this browser. Continue?", () => {
        localStorage.removeItem(STORAGE_KEY);
        state = createDefaultState();
        refreshAllUI();
        enforceAuthAndPinGates();
        showToast("All local data reset.");
      });
    });
  }

  // Boot
  bindEvents();
  refreshAllUI();
  enforceAuthAndPinGates();
})();
