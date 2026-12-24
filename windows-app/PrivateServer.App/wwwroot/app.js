(function () {
  'use strict';

  // ---- Typed RPC Bridge to WPF C# Host ----
  let reqCounter = 0;
  const pendingRpc = new Map();
  const eventListeners = new Map();

  // Device ceiling picker (1..10); delegated so it survives every re-render.
  document.addEventListener('change', async (event) => {
    const select = event.target;
    if (!select || select.id !== 'maxDevicesSelect') return;
    select.disabled = true;
    try {
      const policy = await rpc('server.authPolicy', { maxDevices: Number(select.value) });
      state.maxDevices = policy.maxDevices;
      await refreshServerDashboard();
      renderMain();
      toast(t('maxDevicesSaved'));
    } catch (e) {
      select.value = String(state.maxDevices);
      toast(e.message, true);
    } finally {
      select.disabled = false;
    }
  });

  function rpc(action, payload = {}, files) {
    return new Promise((resolve, reject) => {
      const reqId = String(++reqCounter);
      pendingRpc.set(reqId, { resolve, reject });
      try {
        const message = { reqId, action, payload };
        if (files) window.chrome.webview.postMessageWithAdditionalObjects(message, files);
        else window.chrome.webview.postMessage(message);
      } catch (error) {
        pendingRpc.delete(reqId);
        reject(error);
      }
    });
  }

  function onHostEvent(name, fn) {
    if (!eventListeners.has(name)) eventListeners.set(name, []);
    eventListeners.get(name).push(fn);
  }

  window.chrome.webview.addEventListener('message', (ev) => {
    const msg = ev.data;
    if (!msg || typeof msg !== 'object') return;
    if (msg.reqId && pendingRpc.has(msg.reqId)) {
      const { resolve, reject } = pendingRpc.get(msg.reqId);
      pendingRpc.delete(msg.reqId);
      if (msg.ok) resolve(msg.data);
      else reject(new Error(msg.error || 'Operation failed'));
      return;
    }
    if (msg.event && eventListeners.has(msg.event)) {
      for (const fn of eventListeners.get(msg.event)) fn(msg.data);
    }
  });

  // ---- State ----
  const state = {
    lang: 'ar',
    theme: 'dark',
    role: 'server',
    tab: 'server-dashboard',
    machineName: '',
    shortDeviceFp: '',
    keyExportable: false,
    pipeConnected: false,
    startup: null,
    // Server role data (100% real from admin named pipe)
    serverStatus: null,
    devices: [],
    maxDevices: 10,
    pairStatus: null,
    pairTrustCheck: true,
    sessions: [],
    serverHistory: [],
    approvals: [],
    storage: { disks: [], folders: [] },
    transfers: { active: [], history: [] },
    trash: [],
    logs: [],
    logCategory: '',
    logSeverity: '',
    logSearch: '',
    // Client role data
    servers: [],
    probes: {},
    selectedServerId: '',
    // Remote Viewer state
    viewerOpen: false,
    viewerConnected: false,
    viewerSessionId: '',
    viewerStatus: 'viewerConnecting',
    viewerLocked: false,
    viewerScreens: [],
    viewerMonitor: 0,
    viewerQuality: 1,
    viewerQualityMode: 'auto',
    viewerFpsTarget: 0,
    viewerViewOnly: false,
    viewerOwnerViewOnly: false,
    viewerTrusted: false,
    viewerClipboard: false,
    viewerAudio: false,
    viewerPrivacy: false,
    viewerPrivacyUnsupported: false,
    viewerLockOnEnd: false,
    viewerInputMode: 'mouse', // mouse | touch | both
    viewerMods: 0,
    viewerFps: 0,
    viewerRtt: 0,
    viewerBitrate: 0,
    viewerWidth: 0,
    viewerHeight: 0,
    viewerCursorX: 0.5,
    viewerCursorY: 0.5,
    viewerDrawer: '',
    viewerRoot: '',
    viewerPath: '',
    viewerRoots: [],
    viewerFiles: [],
    viewerNextPage: null,
    viewerSelected: null,
    viewerTransfers: new Map(),
    viewerHistory: [],
    viewerMessages: [],
    viewerBanner: '',
    // Dual-pane File Browser state
    remoteRoots: [],
    filesServerId: '',
    remoteRoot: '',
    remotePath: '',
    remoteKind: '',
    remoteItems: [],
    selectedRemote: null,
    localRoots: { drives: [], quick: [] },
    localPath: '',
    localItems: [],
    selectedLocal: null,
    previewItem: null,
    previewText: '',
    clientTransfers: [],
    // Modals
    activeApproval: null,
    pairModalServerId: '',
  };

  const t = (key) => (window.I18N[state.lang] || window.I18N.ar)[key] || key;

  function esc(str) {
    return String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function fmtBytes(n) {
    if (!Number.isFinite(n) || n <= 0) return '0 B';
    const units = ['B', 'KB', 'MB', 'GB', 'TB'];
    let i = 0; let v = n;
    while (v >= 1024 && i < units.length - 1) { v /= 1024; i++; }
    return `${v >= 100 || i === 0 ? Math.round(v) : v.toFixed(1)} ${units[i]}`;
  }

  function fmtDuration(sec) {
    sec = Math.max(0, Math.floor(sec || 0));
    const h = Math.floor(sec / 3600);
    const m = Math.floor((sec % 3600) / 60);
    const s = sec % 60;
    return h > 0 ? `${h}h ${String(m).padStart(2, '0')}m` : `${m}m ${String(s).padStart(2, '0')}s`;
  }

  function fmtTime(ms) {
    if (!ms) return '—';
    try { return new Date(ms).toLocaleTimeString(state.lang === 'ar' ? 'ar-EG' : 'en-US', { hour12: false }); }
    catch { return '—'; }
  }

  function fmtCode(code) {
    if (!code || code.length !== 10) return code || '—';
    return `${code.slice(0, 3)} ${code.slice(3, 6)} ${code.slice(6)}`;
  }

  function toast(msg, isErr = false) {
    const el = document.createElement('div');
    el.className = 'toast' + (isErr ? ' err' : '');
    el.textContent = msg;
    document.getElementById('toastStack').appendChild(el);
    setTimeout(() => el.remove(), 3600);
  }

  let tailnetPeers = [];
  let tailnetRefreshing = false;
  const ignoredTailnetPeers = new Set();
  const signingTailnetPeers = new Set();

  function renderTailnetNotices() {
    const notices = document.getElementById('tailnetNotices');
    notices.replaceChildren();
    if (!state.pipeConnected) return;
    for (const peer of tailnetPeers) {
      const key = peer.nodeKey;
      if (ignoredTailnetPeers.has(key)) continue;
      const notice = document.createElement('div');
      notice.className = 'toast tailnet-notice';
      const title = document.createElement('div');
      title.textContent = `${t('tailnetPending')}: `;
      const name = document.createElement('bdi');
      name.textContent = peer.name;
      title.append(name);
      const prefix = document.createElement('div');
      prefix.className = 'row-sub ltr';
      prefix.textContent = key.slice(0, 16);
      const actions = document.createElement('div');
      actions.className = 'tailnet-notice-actions';
      const sign = document.createElement('button');
      sign.type = 'button';
      sign.className = 'btn sm primary';
      sign.textContent = t('tailnetSign');
      sign.disabled = signingTailnetPeers.has(key);
      sign.onclick = async () => {
        if (signingTailnetPeers.has(key)) return;
        signingTailnetPeers.add(key);
        sign.disabled = true;
        try {
          await rpc('server.tailnetSign', { nodeKey: key });
          tailnetPeers = tailnetPeers.filter((entry) => entry.nodeKey !== key);
          toast(t('tailnetSigned'));
        } catch {
          toast(t('tailnetSignFailed'), true);
        } finally {
          signingTailnetPeers.delete(key);
          renderTailnetNotices();
          void refreshTailnetNotices();
        }
      };
      const ignore = document.createElement('button');
      ignore.type = 'button';
      ignore.className = 'btn sm';
      ignore.textContent = t('tailnetIgnore');
      ignore.onclick = () => {
        ignoredTailnetPeers.add(key);
        renderTailnetNotices();
      };
      actions.append(sign, ignore);
      notice.append(title, prefix, actions);
      notices.append(notice);
    }
  }

  async function refreshTailnetNotices() {
    if (!state.pipeConnected || tailnetRefreshing) return;
    tailnetRefreshing = true;
    try {
      const result = await rpc('server.tailnetPending');
      const peers = result?.canSign && Array.isArray(result.peers)
        ? result.peers.filter((peer) => /^nodekey:[0-9a-f]{64}$/.test(peer?.nodeKey))
        : [];
      if (JSON.stringify(peers) !== JSON.stringify(tailnetPeers)) {
        tailnetPeers = peers;
        const keys = new Set(peers.map((peer) => peer.nodeKey));
        for (const key of ignoredTailnetPeers) if (!keys.has(key)) ignoredTailnetPeers.delete(key);
        renderTailnetNotices();
      }
    } catch {
      if (tailnetPeers.length) { tailnetPeers = []; renderTailnetNotices(); }
    } finally {
      tailnetRefreshing = false;
    }
  }

  // ---- Chrome Rendering ----
  // Dark, light, then the ten named themes (same set as Rafeeq Al-Darb's text Qur'an); colours in tokens.css.
  const THEMES = ['dark', 'light', 'classic', 'night', 'sepia', 'madinah', 'charcoal',
    'azure', 'emerald', 'parchment', 'rose', 'contrast'];

  function applyThemeAndLang() {
    renderTailnetNotices();
    document.documentElement.setAttribute('data-theme', state.theme);
    document.documentElement.setAttribute('lang', state.lang);
    document.documentElement.setAttribute('dir', state.lang === 'ar' ? 'rtl' : 'ltr');

    document.getElementById('roleServerLabel').textContent = t('roleServer');
    document.getElementById('roleClientLabel').textContent = t('roleClient');
    const themeSelect = document.getElementById('themeSelect');
    themeSelect.replaceChildren(...THEMES.map((id) => {
      const option = document.createElement('option');
      option.value = id;
      option.textContent = t('theme_' + id);
      return option;
    }));
    themeSelect.value = THEMES.includes(state.theme) ? state.theme : 'dark';
    themeSelect.title = t('themeLabel');
    document.getElementById('langBtn').textContent = t('langToggle');
    document.getElementById('supportBtn').textContent = t('supportApp');

    const srvBtn = document.getElementById('roleServerBtn');
    const cliBtn = document.getElementById('roleClientBtn');
    srvBtn.className = 'role-btn' + (state.role === 'server' ? ' active' : '');
    cliBtn.className = 'role-btn' + (state.role === 'client' ? ' client-active' : '');

    renderSidebar();
    renderFooter();
  }

  function renderSidebar() {
    const serverNav = [
      { id: 'server-dashboard', label: t('navDashboard'), badge: state.devices.length || '' },
      { id: 'server-storage', label: t('navStorage'), badge: state.transfers.active.length || '' },
      { id: 'server-logs', label: t('navLogs'), badge: '' },
    ];
    const clientNav = [
      { id: 'client-addressbook', label: t('navAddressBook'), badge: state.servers.length || '' },
      { id: 'client-viewer', label: t('navViewer'), badge: state.viewerConnected ? 'LIVE' : '' },
      { id: 'client-files', label: t('navFiles'), badge: '' },
    ];

    const renderGroup = (elId, title, items) => {
      const el = document.getElementById(elId);
      el.innerHTML = `<div class="nav-label">${esc(title)}</div>` + items.map((item) => `
        <button class="nav-item ${state.tab === item.id ? 'active' : ''}" data-tab="${item.id}" type="button">
          <span class="nav-item-main">${esc(item.label)}</span>
          ${item.badge !== '' ? `<span class="nav-badge">${esc(item.badge)}</span>` : ''}
        </button>`).join('');
      el.querySelectorAll('.nav-item').forEach((btn) => {
        btn.onclick = () => switchTab(btn.dataset.tab);
      });
    };

    renderGroup('navServerGroup', t('navServerGroup'), serverNav);
    renderGroup('navClientGroup', t('navClientGroup'), clientNav);

    const st = state.serverStatus;
    document.getElementById('sideCardDot').className = 'dot ' + (st?.tailscale?.online ? 'live' : 'muted');
    document.getElementById('sideCardHost').textContent = st?.tailscaleHost || st?.tailscale?.dnsName || '—';
    // Which Tailscale account this laptop is signed in with (masked by the server).
    document.getElementById('sideCardAccount').textContent = st?.tailscale?.loginHint
      ? `${t('tailscaleAccount')}: ${st.tailscale.loginHint}` : t('tailscaleNoAccount');
    document.getElementById('sideCardFp').textContent = st?.shortServerFingerprint ? `FP ${st.shortServerFingerprint}` : `CNG ${state.shortDeviceFp}`;

    const chip = document.getElementById('activeSessionChip');
    if (state.sessions.length > 0) {
      chip.classList.remove('hidden');
      const s = state.sessions[0];
      document.getElementById('activeSessionChipText').textContent = `${s.deviceName} · ${s.viewOnly ? t('viewOnly') : t('sessions')}`;
    } else {
      chip.classList.add('hidden');
    }
  }

  function renderFooter() {
    document.getElementById('sbPipeStatus').textContent = state.pipeConnected ? `● ${t('connectedPipe')}` : `○ ${t('disconnectedPipe')}`;
    const lp = state.serverStatus?.localPort ?? 4872;
    const tp = state.serverStatus?.tailscalePort ?? 10000;
    document.getElementById('sbPorts').textContent = `127.0.0.1:${lp} · TLS :${tp}`;
    document.getElementById('sbKeyStatus').textContent = `${t('deviceKeyStatus')}: ${state.shortDeviceFp}`;
  }

  async function switchTab(tabId) {
    if (state.tab === 'client-viewer' && tabId !== 'client-viewer' && state.viewerOpen)
      await stopRemoteStream();
    state.tab = tabId;
    state.role = tabId.startsWith('client-') ? 'client' : 'server';
    applyThemeAndLang();
    renderMain();
    if (tabId === 'server-dashboard') await refreshServerDashboard();
    else if (tabId === 'server-storage') await refreshServerStorage();
    else if (tabId === 'server-logs') await refreshServerLogs();
    else if (tabId === 'client-addressbook') renderMain();
    else if (tabId === 'client-viewer') await initClientViewer();
    else if (tabId === 'client-files') await initClientFiles();
  }

  // ---- Server Data Loaders ----
  async function refreshServerDashboard() {
    try {
      const [status, devData, pairStatus, sessData, trData] = await Promise.all([
        rpc('server.status'),
        rpc('server.devices'),
        rpc('server.pairStatus'),
        rpc('server.sessions'),
        rpc('server.transfers'),
      ]);
      state.pipeConnected = true;
      state.serverStatus = status;
      state.devices = devData.devices || [];
      state.maxDevices = devData.maxDevices || 10;
      state.pairStatus = pairStatus;
      state.sessions = sessData.sessions || [];
      state.serverHistory = sessData.history || [];
      state.approvals = sessData.approvals || [];
      state.transfers = trData || { active: [], history: [] };
      syncApprovalModal();
    } catch {
      state.pipeConnected = false;
    }
    renderSidebar();
    renderFooter();
    if (state.tab === 'server-dashboard') renderMain();
  }

  async function refreshServerStorage() {
    try {
      const [storage, transfers, trash] = await Promise.all([
        rpc('server.storage'),
        rpc('server.transfers'),
        rpc('server.trash'),
      ]);
      state.storage = storage || { disks: [], folders: [] };
      state.transfers = transfers || { active: [], history: [] };
      state.trash = trash?.entries || [];
    } catch (e) { toast(e.message, true); }
    if (state.tab === 'server-storage') renderMain();
  }

  async function refreshServerLogs() {
    try {
      const [logsData, startup] = await Promise.all([
        rpc('server.logs', { category: state.logCategory, severity: state.logSeverity, limit: 200 }),
        rpc('app.startupStatus'),
      ]);
      state.logs = logsData?.logs || [];
      state.startup = startup;
    } catch (e) { toast(e.message, true); }
    if (state.tab === 'server-logs') renderMain();
  }

  // ---- Main View Router ----
  function renderMain() {
    const main = document.getElementById('mainView');
    main.className = (state.tab === 'client-viewer' || state.tab === 'client-files') ? 'main flush' : 'main';
    if (state.tab === 'server-dashboard') renderServerDashboard(main);
    else if (state.tab === 'server-storage') renderServerStorage(main);
    else if (state.tab === 'server-logs') renderServerLogs(main);
    else if (state.tab === 'client-addressbook') renderClientAddressBook(main);
    else if (state.tab === 'client-viewer') renderClientViewer(main);
    else if (state.tab === 'client-files') renderClientFiles(main);
  }

  // ---- 1. Server Dashboard ----
  function renderServerDashboard(main) {
    const st = state.serverStatus;
    const ps = state.pairStatus;
    const remainingSec = ps?.active ? Math.max(0, Math.ceil((ps.expiresAt - Date.now()) / 1000)) : 0;
    const qrPayload = ps?.active && ps.code ? JSON.stringify({ host: st?.tailscaleHost || '', port: st?.tailscalePort || 10000, code: ps.code }) : '';

    main.innerHTML = `
      <section class="hero">
        <div class="hero-info">
          <div class="hero-status">
            <span class="dot ${st ? 'live' : 'red'}"></span>
            <span>${esc(st ? t('serverRunning') : t('serverOffline'))}</span>
          </div>
          <div class="hero-title">${esc(st?.device || state.machineName || 'Private Remote Control')}</div>
          <div class="hero-sub">
            <span class="ltr">${esc(st?.tailscaleHost ? `https://${st.tailscaleHost}:${st.tailscalePort}` : `127.0.0.1:${st?.localPort ?? 4872}`)}</span>
            ${st?.shortServerFingerprint ? `<span class="ltr">FP ${esc(st.shortServerFingerprint)}</span>` : ''}
          </div>
        </div>
        <div class="hero-metrics">
          <div class="hm-box"><div class="hm-k">${esc(t('uptime'))}</div><div class="hm-v ltr">${esc(st ? fmtDuration(st.uptimeSec) : '—')}</div></div>
          <div class="hm-box"><div class="hm-k">${esc(t('devices'))}</div><div class="hm-v ltr">${state.devices.length} / ${state.maxDevices}</div></div>
          <div class="hm-box"><div class="hm-k">${esc(t('trusted'))}</div><div class="hm-v ltr">${state.devices.filter((d) => d.trusted).length}</div></div>
        </div>
        <div class="hero-actions">
          ${st ? `<button class="btn" id="heroRenameBtn" type="button">${esc(t('renameLaptop'))}</button>` : ''}
          <button class="btn primary" id="heroRefreshBtn" type="button">${esc(t('refresh'))}</button>
        </div>
      </section>

      <div class="grid-12-8">
        <!-- Pairing Card -->
        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('pairingCard'))}</div>
            ${ps?.active ? `<span class="pill lime ltr" id="pairCountdownPill">${Math.floor(remainingSec / 60)}:${String(remainingSec % 60).padStart(2, '0')} · ${ps.remaining}/5</span>` : ''}
          </div>
          <label class="check-row">
            <input type="checkbox" id="pairTrustCheckbox" ${state.pairTrustCheck ? 'checked' : ''}>
            <span>${esc(t('pairingTrustCheck'))}</span>
          </label>
          ${ps?.active && ps.code ? `
            <div class="pair-box">
              <div class="list-stack">
                <div class="pair-code">${esc(fmtCode(ps.code))}</div>
                <div class="row-sub">${esc(t('pairingHint'))}</div>
                <div class="row-actions">
                  <button class="btn sm primary" id="btnCopyPairCode" type="button">${esc(t('pairingCopyCode'))}</button>
                  <button class="btn sm danger" id="btnCancelPairCode" type="button">${esc(t('pairingCancel'))}</button>
                </div>
              </div>
              <div class="qr-frame">${window.renderQrSvg(qrPayload)}</div>
            </div>
          ` : `
            <div class="row-actions">
              <button class="btn primary" id="btnCreatePairCode" type="button">${esc(t('pairingGenerate'))}</button>
            </div>
            <div class="card-sub">${esc(t('pairingHint'))}</div>
          `}
          ${ps?.lastPaired ? `
            <div class="row-item">
              <div class="row-main">
                <div class="row-ico">✓</div>
                <div>
                  <div class="row-title">${esc(ps.lastPaired.deviceName)} ${ps.lastPaired.trusted ? `<span class="pill lime">${esc(t('trusted'))}</span>` : ''}</div>
                  <div class="row-sub">${esc(t('pairingCompare'))}: <span class="ltr">${esc(ps.lastPaired.compareFingerprint)}</span></div>
                </div>
              </div>
            </div>
          ` : ''}
        </section>

        <!-- Tailscale Posture Card -->
        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('tailscaleCard'))}</div>
            <span class="pill ${st?.tailscale?.online ? 'lime' : 'red'}">${esc(st?.tailscale?.backendState || 'Offline')}</span>
          </div>
          <div class="kv-grid">
            <div class="kv"><div class="kv-k">${esc(t('tailnetHost'))}</div><div class="kv-v ltr">${esc(st?.tailscaleHost || st?.tailscale?.dnsName || '—')}</div></div>
            <div class="kv"><div class="kv-k">${esc(t('tailnetIps'))}</div><div class="kv-v ltr">${esc((st?.tailscale?.ips || []).join(', ') || '—')}</div></div>
            <div class="kv"><div class="kv-k">${esc(t('tailnetServe'))}</div><div class="kv-v">${st?.tailscale?.serveConfigured ? `HTTPS :${st.tailscalePort}` : '—'}</div></div>
            <div class="kv"><div class="kv-k">${esc(t('tailnetLock'))}</div><div class="kv-v">${st?.tailscale?.tailnetLockEnabled ? 'Enabled' : 'Not enabled'}</div></div>
          </div>
          <div class="row-sub">${esc(t('legacyPolicyDesc'))}</div>
        </section>
      </div>

      <div class="grid-2">
        <!-- Live Sessions -->
        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('liveSessionsCard'))}</div>
            <span class="pill ${state.sessions.length ? 'gold' : ''}">${state.sessions.length}</span>
          </div>
          ${st?.lockScreenServiceInstalled ? '' : `<div class="row-sub">${esc(t('lockScreenSessionUnavailable'))}</div>`}
          ${state.sessions.length === 0 ? `<div class="empty-box"><div>${esc(t('noLiveSessions'))}</div></div>` : `
            <div class="list-stack">
              ${state.sessions.map((s) => `
                <div class="row-item">
                  <div class="row-main">
                    <div class="row-ico ${s.viewOnly ? 'gold' : ''}">●</div>
                    <div>
                      <div class="row-title">
                        ${esc(s.deviceName)}
                        ${s.trusted ? `<span class="pill lime">${esc(t('trusted'))}</span>` : `<span class="pill gold">${esc(t('untrusted'))}</span>`}
                        ${s.viewOnly ? `<span class="pill gold">${esc(t('viewOnly'))}</span>` : ''}
                        ${s.privacyActive ? `<span class="pill gold">${esc(t('blankPc'))}</span>` : ''}
                        ${s.clipboardEnabled ? `<span class="pill">${esc(t('clipboard'))}</span>` : ''}
                        ${s.lockOnEnd ? `<span class="pill">${esc(t('lockOnEnd'))}</span>` : ''}
                      </div>
                      <div class="row-sub">${esc(s.monitor === -1 ? t('allMonitors') : `${t('monitorLabel')} ${s.monitor + 1}`)} · Q${s.quality} · ${fmtTime(s.startedAt)}</div>
                    </div>
                  </div>
                  <div class="row-actions">
                    <button class="btn sm gold" data-vo-session="${esc(s.id)}" data-vo-next="${!s.viewOnly}" type="button">${esc(s.viewOnly ? t('allowControl') : t('viewOnly'))}</button>
                    <button class="btn sm danger" data-end-session="${esc(s.id)}" type="button">${esc(t('endSession'))}</button>
                  </div>
                </div>`).join('')}
            </div>
          `}
        </section>

        ${renderHistory(state.serverHistory)}

        <!-- Paired Devices -->
        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('pairedDevicesCard'))}</div>
            <span class="pill ltr">${state.devices.length} / ${state.maxDevices}</span>
            <label class="row-sub" style="display:flex;align-items:center;gap:6px;margin-inline-start:auto">
              ${esc(t('maxDevicesLabel'))}
              <select id="maxDevicesSelect" class="ltr">
                ${[1,2,3,4,5,6,7,8,9,10].map((n) => `<option value="${n}" ${n === state.maxDevices ? 'selected' : ''}>${n}</option>`).join('')}
              </select>
            </label>
          </div>
          ${state.devices.length > state.maxDevices ? `<div class="row-sub" style="color:var(--gold,#e0b050)">${esc(t('maxDevicesOver'))}</div>` : ''}
          ${state.devices.length === 0 ? `<div class="empty-box"><div>${esc(t('noPairedDevices'))}</div></div>` : `
            <div class="list-stack">
              ${state.devices.map((d) => `
                <div class="row-item">
                  <div class="row-main">
                    <div class="row-ico ${d.platform === 'windows' ? 'sky' : ''}">${d.platform === 'windows' ? '💻' : '📱'}</div>
                    <div>
                      <div class="row-title">
                        ${esc(d.deviceName)}
                        ${d.trusted ? `<span class="pill lime">${esc(t('trusted'))}</span>` : `<span class="pill">${esc(t('untrusted'))}</span>`}
                        ${d.legacy ? `<span class="pill gold">1.1.5</span>` : ''}
                      </div>
                      <div class="row-sub ltr">${esc(d.keyAlgorithm)} · FP ${esc(d.shortFingerprint)} · ${esc(fmtTime(d.lastSeen))}</div>
                    </div>
                  </div>
                  <div class="row-actions">
                    <button class="btn sm ${d.trusted ? '' : 'primary'}" data-trust-dev="${esc(d.id)}" data-trust-val="${!d.trusted}" type="button">${esc(d.trusted ? t('removeTrusted') : t('makeTrusted'))}</button>
                    <button class="btn sm danger" data-revoke-dev="${esc(d.id)}" type="button">${esc(t('revoke'))}</button>
                  </div>
                </div>`).join('')}
            </div>
          `}
        </section>
      </div>

      <div class="grid-3">
        <!-- Windows Sign-in (RDP/NLA) -->
        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('rdpCard'))}</div>
            <span class="pill ${st?.rdp?.configured ? 'lav' : ''}">${st?.rdp?.configured ? 'NLA Active' : 'Not Configured'}</span>
          </div>
          <div class="kv"><div class="kv-k">Port & Policy</div><div class="kv-v ltr">TCP ${st?.rdp?.port ?? 33489} · NLA Required</div></div>
          <div class="kv"><div class="kv-k">Cert SHA-256</div><div class="kv-v ltr">${esc(st?.rdp?.fingerprint || '—')}</div></div>
        </section>

        <!-- Google Drive -->
        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('driveCard'))}</div>
            <span class="pill ${st?.driveConnected ? 'lime' : ''}">${st?.driveConnected ? 'Connected' : 'Unlinked'}</span>
          </div>
          <div class="card-sub">OAuth scope: <span class="ltr">drive.file</span></div>
          <div class="card-sub">FFmpeg Transcode: <strong>${st?.transcodeReady ? 'Ready' : 'Unavailable'}</strong></div>
        </section>

        <!-- Android APK Update -->
        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('apkCard'))}</div>
            <span class="pill sky ltr">${esc(st?.apk?.version ? `v${st.apk.version}` : '—')}</span>
          </div>
          <div class="kv"><div class="kv-k">${esc(st?.apk?.name || 'Private-Remote-Control.apk')}</div><div class="kv-v ltr">${esc(st?.apk?.sha256 ? st.apk.sha256.slice(0, 24) + '…' : '—')}</div></div>
          <div class="row-actions">
            <button class="btn sm" id="btnCopyApkUrl" type="button" ${st?.apk?.installUrl ? '' : 'disabled'}>${esc(t('copyLink'))}</button>
            <button class="btn sm primary" id="btnQrApkUrl" type="button" ${st?.apk?.installUrl ? '' : 'disabled'}>${esc(t('showQr'))}</button>
          </div>
        </section>
      </div>
    `;

    // Wire events
    document.getElementById('heroRefreshBtn').onclick = () => refreshServerDashboard();
    const renameBtn = document.getElementById('heroRenameBtn');
    if (renameBtn) renameBtn.onclick = async () => {
      const name = prompt(t('renameLaptopPrompt'), st.device || '');
      if (name === null) return;
      try {
        await rpc('server.laptopName', { name });
        refreshServerDashboard();
      } catch (e) { toast(e.message, true); }
    };
    document.getElementById('pairTrustCheckbox').onchange = (e) => { state.pairTrustCheck = e.target.checked; };
    const createBtn = document.getElementById('btnCreatePairCode');
    if (createBtn) createBtn.onclick = async () => {
      try {
        await rpc('server.pairCreate', { trustOnPair: state.pairTrustCheck });
        await refreshServerDashboard();
      } catch (e) { toast(e.message, true); }
    };
    const cancelBtn = document.getElementById('btnCancelPairCode');
    if (cancelBtn) cancelBtn.onclick = async () => {
      await rpc('server.pairCancel');
      await refreshServerDashboard();
    };
    const copyCodeBtn = document.getElementById('btnCopyPairCode');
    if (copyCodeBtn) copyCodeBtn.onclick = async () => {
      await rpc('app.copyText', { text: state.pairStatus.code });
      toast('Copied');
    };
    document.getElementById('btnCopyApkUrl').onclick = async () => {
      await rpc('app.copyText', { text: st.apk.installUrl });
      toast('Copied /install URL');
    };
    document.getElementById('btnQrApkUrl').onclick = () => openQrModal(st.apk.name, st.apk.installUrl);

    main.querySelectorAll('[data-vo-session]').forEach((btn) => {
      btn.onclick = async () => {
        try {
          await rpc('server.sessionViewOnly', { id: btn.dataset.voSession, viewOnly: btn.dataset.voNext === 'true' });
          await refreshServerDashboard();
        } catch (e) { toast(e.message, true); }
      };
    });
    main.querySelectorAll('[data-end-session]').forEach((btn) => {
      btn.onclick = async () => {
        try {
          await rpc('server.sessionEnd', { id: btn.dataset.endSession });
          await refreshServerDashboard();
        } catch (e) { toast(e.message, true); }
      };
    });
    main.querySelectorAll('[data-trust-dev]').forEach((btn) => {
      btn.onclick = async () => {
        try {
          await rpc('server.deviceTrust', { id: btn.dataset.trustDev, trusted: btn.dataset.trustVal === 'true' });
          await refreshServerDashboard();
        } catch (e) { toast(e.message, true); }
      };
    });
    main.querySelectorAll('[data-revoke-dev]').forEach((btn) => {
      btn.onclick = async () => {
        try {
          await rpc('server.deviceRevoke', { id: btn.dataset.revokeDev });
          await refreshServerDashboard();
        } catch (e) { toast(e.message, true); }
      };
    });
  }

  // ---- 2. Server Storage, Transfers & Trash ----
  function renderServerStorage(main) {
    const { disks = [], folders = [] } = state.storage;
    const { active = [], history = [] } = state.transfers;

    main.innerHTML = `
      <div class="grid-2">
        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('disksCard'))}</div>
            <span class="pill lime">${esc(t('trusted'))}: R/W</span>
          </div>
          <div class="card-sub">${esc(t('disksPolicyNote'))}</div>
          <div class="list-stack">
            ${disks.length === 0 ? `<div class="empty-box">No mounted disks</div>` : disks.map((d) => {
              const used = Math.max(0, (d.totalBytes || 0) - (d.freeBytes || 0));
              const pct = d.totalBytes > 0 ? Math.min(100, Math.round((used / d.totalBytes) * 100)) : 0;
              return `
                <div class="row-item" style="flex-direction:column;align-items:stretch;gap:8px">
                  <div style="display:flex;justify-content:space-between;align-items:center;gap:8px">
                    <div class="row-title">${esc(d.label)} <span class="ltr row-sub">${esc(d.base)}</span></div>
                    <span class="pill ltr">${esc(fmtBytes(d.freeBytes))} free / ${esc(fmtBytes(d.totalBytes))} (${pct}%)</span>
                  </div>
                  <div class="bar-track" style="width:100%"><div class="bar-fill ${pct > 85 ? 'gold' : ''}" style="width:${pct}%"></div></div>
                </div>`;
            }).join('')}
          </div>
        </section>

        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('foldersCard'))}</div>
            <button class="btn sm" id="btnRefreshStorage" type="button">${esc(t('refresh'))}</button>
          </div>
          <div class="list-stack">
            ${folders.map((f) => `
              <div class="row-item">
                <div class="row-main">
                  <div class="row-ico gold">📁</div>
                  <div>
                    <div class="row-title">${esc(f.label)}</div>
                    <div class="row-sub ltr">${esc(f.base)}</div>
                  </div>
                </div>
                <div class="row-actions">
                  <button class="btn sm ${f.writable ? 'primary' : ''}" data-toggle-root="${esc(f.id)}" data-next-w="${!f.writable}" type="button">
                    ${esc(f.writable ? t('readWrite') : t('readOnly'))}
                  </button>
                  <button class="btn sm" data-open-path="${esc(f.base)}" type="button">${esc(t('openFolder'))}</button>
                </div>
              </div>`).join('')}
          </div>
        </section>
      </div>

      <div class="grid-2">
        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('transfersCard'))}</div>
            <span class="pill sky">${active.length} active</span>
          </div>
          ${active.length === 0 && history.length === 0 ? `<div class="empty-box">${esc(t('noTransfers'))}</div>` : `
            <div class="list-stack">
              ${active.map((tr) => {
                const pct = tr.totalBytes > 0 ? Math.round((tr.transferredBytes / tr.totalBytes) * 100) : 0;
                return `
                  <div class="row-item" style="flex-direction:column;align-items:stretch">
                    <div style="display:flex;justify-content:space-between">
                      <span class="row-title">${esc(tr.name)} <span class="pill sky">${esc(tr.direction)}</span></span>
                      <span class="ltr row-sub">${pct}% · ${esc(fmtBytes(tr.speedBps))}/s</span>
                    </div>
                    <div class="bar-track"><div class="bar-fill sky" style="width:${pct}%"></div></div>
                  </div>`;
              }).join('')}
              ${history.slice(0, 8).map((tr) => `
                <div class="row-item">
                  <div class="row-main">
                    <div>
                      <div class="row-title">${esc(tr.name)} <span class="pill ${tr.status === 'completed' ? 'lime' : 'red'}">${esc(tr.status)}</span></div>
                      <div class="row-sub ltr">${esc(tr.direction)} · ${esc(fmtBytes(tr.totalBytes))} · ${esc(tr.deviceName || '—')}</div>
                    </div>
                  </div>
                </div>`).join('')}
            </div>
          `}
        </section>

        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('trashCard'))}</div>
            <span class="pill">${state.trash.length}</span>
          </div>
          ${state.trash.length === 0 ? `<div class="empty-box">${esc(t('noTrash'))}</div>` : `
            <div class="list-stack">
              ${state.trash.map((item) => `
                <div class="row-item">
                  <div class="row-main">
                    <div>
                      <div class="row-title">${esc(item.name)}</div>
                      <div class="row-sub ltr">${esc(item.root)}/${esc(item.path)} · ${esc(fmtBytes(item.size || 0))}</div>
                    </div>
                  </div>
                  <div class="row-actions">
                    <button class="btn sm primary" data-restore-root="${esc(item.root)}" data-restore-id="${esc(item.id)}" type="button">${esc(t('restore'))}</button>
                    <button class="btn sm danger" data-del-root="${esc(item.root)}" data-del-id="${esc(item.id)}" type="button">${esc(t('deleteForever'))}</button>
                  </div>
                </div>`).join('')}
            </div>
          `}
        </section>
      </div>
    `;

    document.getElementById('btnRefreshStorage').onclick = () => refreshServerStorage();
    main.querySelectorAll('[data-toggle-root]').forEach((btn) => {
      btn.onclick = async () => {
        try {
          await rpc('server.setRootWritable', { id: btn.dataset.toggleRoot, writable: btn.dataset.nextW === 'true' });
          await refreshServerStorage();
        } catch (e) { toast(e.message, true); }
      };
    });
    main.querySelectorAll('[data-open-path]').forEach((btn) => {
      btn.onclick = () => rpc('app.openPath', { path: btn.dataset.openPath }).catch((e) => toast(e.message, true));
    });
    main.querySelectorAll('[data-restore-id]').forEach((btn) => {
      btn.onclick = async () => {
        try {
          await rpc('server.trashRestore', { root: btn.dataset.restoreRoot, id: btn.dataset.restoreId });
          await refreshServerStorage();
        } catch (e) { toast(e.message, true); }
      };
    });
    main.querySelectorAll('[data-del-id]').forEach((btn) => {
      btn.onclick = async () => {
        try {
          await rpc('server.trashDelete', { root: btn.dataset.delRoot, id: btn.dataset.delId });
          await refreshServerStorage();
        } catch (e) { toast(e.message, true); }
      };
    });
  }

  // ---- 3. Server Logs & Settings ----
  function renderServerLogs(main) {
    const st = state.serverStatus;
    const filtered = state.logs.filter((l) => !state.logSearch || l.message.toLowerCase().includes(state.logSearch.toLowerCase()));

    main.innerHTML = `
      <div class="grid-12-8">
        <section class="card">
          <div class="card-head">
            <div class="card-title">${esc(t('logsCard'))}</div>
            <div class="row-actions">
              <select class="input" id="logCatSelect" style="height:29px">
                <option value="">All</option>
                <option value="security" ${state.logCategory === 'security' ? 'selected' : ''}>Security</option>
                <option value="session" ${state.logCategory === 'session' ? 'selected' : ''}>Sessions</option>
                <option value="transfer" ${state.logCategory === 'transfer' ? 'selected' : ''}>Transfers</option>
                <option value="system" ${state.logCategory === 'system' ? 'selected' : ''}>System</option>
              </select>
              <button class="btn sm" id="btnExportLogs" type="button">${esc(t('exportJson'))}</button>
            </div>
          </div>
          <input class="input" id="logSearchInput" value="${esc(state.logSearch)}" placeholder="Filter logs...">
          <div class="log-list">
            ${filtered.length === 0 ? `<div class="empty-box">No log entries</div>` : filtered.map((l) => `
              <div class="log-row">
                <span class="ltr row-sub">${esc(fmtTime(l.ts))}</span>
                <span class="pill ${l.severity === 'warn' ? 'gold' : l.severity === 'error' ? 'red' : 'sky'}">${esc(l.category)}</span>
                <div>${esc(l.message)}</div>
              </div>`).join('')}
          </div>
        </section>

        <section class="card">
          <div class="card-title">${esc(t('settingsCard'))}</div>
          <div class="list-stack">
            <div class="card-sub">${esc(t('portsLocked'))}</div>
            <div class="kv-grid">
              <div class="kv"><div class="kv-k">Local Loopback (Locked)</div><div class="kv-v ltr">127.0.0.1:${st?.localPort ?? 4872}</div></div>
              <div class="kv"><div class="kv-k">Tailscale Serve TLS</div><div class="kv-v ltr">TCP ${st?.tailscalePort ?? 10000}</div></div>
              <div class="kv"><div class="kv-k">Windows Sign-in NLA</div><div class="kv-v ltr">TCP ${st?.rdp?.port ?? 33489}</div></div>
              <div class="kv"><div class="kv-k">Admin Channel</div><div class="kv-v ltr">Named Pipe (User ACL)</div></div>
            </div>

            <div class="row-item">
              <div>
                <div class="row-title">${esc(t('serverTaskLabel'))}</div>
                <div class="row-sub ltr">Private Remote Control - Windows companion (${esc(state.startup?.serverTaskState || 'Unknown')})</div>
              </div>
              <span class="pill ${state.startup?.serverTaskEnabled ? 'lime' : ''}">${state.startup?.serverTaskEnabled ? 'Enabled' : 'Manual'}</span>
            </div>

            <div class="row-item">
              <div>
                <div class="row-title">${esc(t('appAutoStartLabel'))}</div>
                <div class="row-sub ltr">Private Remote Control - Windows App</div>
              </div>
              <button class="btn sm ${state.startup?.appAutoStartEnabled ? 'primary' : ''}" id="btnToggleAppAutoStart" type="button">
                ${state.startup?.appAutoStartEnabled ? 'ON' : 'OFF'}
              </button>
            </div>
          </div>
        </section>
      </div>
    `;

    document.getElementById('logCatSelect').onchange = (e) => { state.logCategory = e.target.value; refreshServerLogs(); };
    document.getElementById('logSearchInput').oninput = (e) => { state.logSearch = e.target.value; renderMain(); };
    document.getElementById('btnExportLogs').onclick = async () => {
      await rpc('app.copyText', { text: JSON.stringify(state.logs, null, 2) });
      toast('Audit logs copied as JSON');
    };
    document.getElementById('btnToggleAppAutoStart').onclick = async () => {
      try {
        state.startup = await rpc('app.setAutoStart', { enable: !state.startup?.appAutoStartEnabled });
        renderMain();
      } catch (e) { toast(e.message, true); }
    };
  }

  // ---- 4. Client Address Book ----
  function renderClientAddressBook(main) {
    main.innerHTML = `
      <section class="card">
        <div class="card-title">${esc(t('navAddressBook'))}</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap">
          <input class="input ltr" id="quickAddAddress" style="flex:1;min-width:260px" placeholder="${esc(t('quickConnectPlaceholder'))}">
          <input class="input" id="quickAddName" style="width:180px" placeholder="Name (optional)">
          <button class="btn primary" id="btnAddServer" type="button">${esc(t('addServer'))}</button>
        </div>
        <div class="card-sub">TLS 1.3 · CA + Hostname Validation · Server Public-Key Pinning · Non-Exportable CNG Key (<span class="ltr">${esc(state.shortDeviceFp)}</span>)</div>
      </section>

      <section class="card">
        <div class="card-head">
          <div class="card-title">${esc(t('savedServers'))}</div>
          <span class="pill sky">${state.servers.length}</span>
        </div>
        ${state.servers.length === 0 ? `<div class="empty-box">${esc(t('noSavedServers'))}</div>` : `
          <div class="grid-2">
            ${state.servers.map((srv) => {
              const p = state.probes[srv.id];
              const isPaired = Boolean(srv.deviceId);
              return `
                <div class="row-item" style="flex-direction:column;align-items:stretch;gap:10px">
                  <div style="display:flex;justify-content:space-between;align-items:start;gap:8px">
                    <div>
                      <div class="row-title">
                        <span class="dot ${p?.online ? 'live' : 'muted'}"></span>
                        ${esc(srv.name || srv.host)}
                        ${isPaired ? (srv.trusted ? `<span class="pill lime">${esc(t('trusted'))}</span>` : `<span class="pill gold">${esc(t('untrusted'))}</span>`) : `<span class="pill">Unpaired</span>`}
                      </div>
                      <div class="row-sub ltr">https://${esc(srv.host)}:${srv.port} ${p?.rttMs ? `· ${p.rttMs} ms` : ''}</div>
                      ${srv.shortServerFingerprint ? `<div class="row-sub ltr">Pinned Server FP: ${esc(srv.shortServerFingerprint)}</div>` : ''}
                    </div>
                    <button class="btn sm danger" data-del-srv="${esc(srv.id)}" type="button">${esc(t('deleteServer'))}</button>
                  </div>
                  <div class="row-actions">
                    <button class="btn sm" data-probe-srv="${esc(srv.id)}" type="button">${esc(t('probe'))}</button>
                    <button class="btn sm ${isPaired ? '' : 'primary'}" data-pair-srv="${esc(srv.id)}" type="button">${esc(t('pairNow'))}</button>
                    <button class="btn sm primary" data-ctrl-srv="${esc(srv.id)}" type="button" ${isPaired ? '' : 'disabled'}>${esc(t('remoteControl'))}</button>
                    <button class="btn sm sky" data-files-srv="${esc(srv.id)}" type="button" ${isPaired ? '' : 'disabled'}>${esc(t('browseFiles'))}</button>
                    <button class="btn sm" disabled title="${esc(t('rdpPinnedUnavailable'))}" type="button">${esc(t('windowsSignIn'))}</button>
                  </div>
                </div>`;
            }).join('')}
          </div>
        `}
      </section>
    `;

    document.getElementById('btnAddServer').onclick = async () => {
      try {
        const address = document.getElementById('quickAddAddress').value.trim();
        const name = document.getElementById('quickAddName').value.trim();
        const saved = await rpc('client.saveServer', { address, name });
        state.servers = await rpc('client.listServers');
        state.selectedServerId = saved.id;
        renderSidebar();
        renderMain();
        toast('Server added');
      } catch (e) { toast(e.message, true); }
    };

    main.querySelectorAll('[data-del-srv]').forEach((btn) => {
      btn.onclick = async () => {
        await rpc('client.deleteServer', { id: btn.dataset.delSrv });
        state.servers = await rpc('client.listServers');
        renderSidebar();
        renderMain();
      };
    });
    main.querySelectorAll('[data-probe-srv]').forEach((btn) => {
      btn.onclick = async () => {
        const id = btn.dataset.probeSrv;
        const res = await rpc('client.probe', { serverId: id });
        state.probes[id] = res;
        state.servers = await rpc('client.listServers');
        if (!res.online) toast(res.error || 'Offline', true);
        renderMain();
      };
    });
    main.querySelectorAll('[data-pair-srv]').forEach((btn) => {
      btn.onclick = () => openPairModal(btn.dataset.pairSrv);
    });
    main.querySelectorAll('[data-ctrl-srv]').forEach((btn) => {
      btn.onclick = () => { state.selectedServerId = btn.dataset.ctrlSrv; switchTab('client-viewer'); };
    });
    main.querySelectorAll('[data-files-srv]').forEach((btn) => {
      btn.onclick = () => { state.selectedServerId = btn.dataset.filesSrv; switchTab('client-files'); };
    });
  }

  function viewerRpc(action, props = {}, files) {
    return rpc(action, { serverId: state.selectedServerId, ...props }, files);
  }

  async function initClientViewer() {
    state.selectedServerId ||= state.servers.find((server) => server.deviceId)?.id || '';
    const id = state.selectedServerId;
    state.viewerScreens = [];
    state.viewerHistory = [];
    state.viewerRoot = state.filesServerId === id ? state.remoteRoot : '';
    state.viewerPath = state.filesServerId === id ? state.remotePath : '';
    state.viewerRoots = [];
    state.viewerFiles = [];
    state.viewerSelected = null;
    if (id) {
      const [screens, history] = await Promise.allSettled([viewerRpc('client.screens'), viewerRpc('client.desktopHistory')]);
      if (state.selectedServerId !== id) return;
      if (screens.status === 'fulfilled' && Array.isArray(screens.value)) {
        state.viewerScreens = screens.value.filter((screen) => Number.isInteger(screen.id) && screen.id >= 0 && screen.id <= 15);
        if (state.viewerScreens.length > 1) state.viewerScreens.push({ id: -1 });
      }
      if (!state.viewerScreens.some((screen) => screen.id === state.viewerMonitor)) state.viewerMonitor = 0;
      if (history.status === 'fulfilled') state.viewerHistory = history.value;
    }
    if (state.tab === 'client-viewer') renderMain();
  }

  function renderHistory(history, showTitle = true) {
    const reasons = { 'admin-stopped': 'historyStopped', 'local-stopped': 'historyStopped', closed: 'historyClosed',
      revoked: 'historyRevoked', untrusted: 'historyUntrusted', terminated: 'historyStopped' };
    return `<section class="card session-history">
      ${showTitle ? `<div class="card-head"><div class="card-title">${esc(t('sessionHistory'))}</div></div>` : ''}
      ${history.length ? history.map((item) => `<div class="row-item history-row">
        <bdi>${esc(item.deviceName)}</bdi>
        <span>${esc(item.platform === 'windows' ? t('platformWindows') : item.platform === 'android' ? t('platformAndroid') : item.platform)}</span>
        <time>${esc(new Date(item.startedAt).toLocaleString(state.lang === 'ar' ? 'ar-EG' : 'en-US'))}</time>
        <span class="ltr">${esc(fmtDuration(item.durationMs / 1000))}</span>
        <span>${esc(Object.hasOwn(reasons, item.reason) ? t(reasons[item.reason]) : item.reason)}</span>
      </div>`).join('') : `<div class="empty-box">${esc(t('noHistory'))}</div>`}
    </section>`;
  }

  function viewerButton(id, label, disabled = false, pressed = null, extra = '') {
    return `<button type="button" class="btn sm ${pressed ? 'gold' : ''} ${extra}" id="${id}" ${disabled ? 'disabled' : ''}
      ${pressed === null ? '' : `aria-pressed="${pressed}"`}>${esc(label)}</button>`;
  }

  function viewerSelect(id, label, choices, current, disabled = false) {
    return `<select class="input" id="${id}" aria-label="${esc(label)}" ${disabled ? 'disabled' : ''}>
      ${choices.map(([value, name]) => `<option value="${esc(value)}" ${String(value) === String(current) ? 'selected' : ''}>${esc(name)}</option>`).join('')}
    </select>`;
  }

  function renderClientViewer(main) {
    if (document.activeElement?.id === 'remoteKeyboard')
      viewerRpc('client.viewerFocus', { focused: false }).catch(() => {});
    const paired = state.servers.filter((server) => server.deviceId);
    const canControl = state.viewerConnected && !state.viewerViewOnly && !state.viewerLocked;
    const trustedControl = canControl && state.viewerTrusted;
    const canRestart = state.viewerConnected && state.viewerTrusted && !state.viewerViewOnly;
    const drawer = state.viewerDrawer;
    const btn = viewerButton;
    const select = viewerSelect;
    main.innerHTML = `<div class="viewer-shell">
      <div class="viewer-toolbar"><div class="tb-group">
        ${select('viewerServer', t('navViewer'), paired.length ? paired.map(s => [s.id, s.name || s.host]) : [['', '—']],
          state.selectedServerId, state.viewerOpen)}
        ${btn('viewerConnection', t(state.viewerOpen ? 'disconnectStream' : 'connectStream'), !state.selectedServerId,
          null, state.viewerOpen ? 'danger' : 'primary')}
        ${select('viewerMonitor', t('monitorLabel'), (state.viewerScreens.length ? state.viewerScreens : [{ id: 0 }]).map(m =>
          [m.id, m.id === -1 ? t('allMonitors') : `${t('monitorLabel')} ${m.id + 1}${m.width ? ` \u2066(${Number(m.width)}×${Number(m.height)})\u2069` : ''}`]),
          state.viewerMonitor, state.viewerOpen && !state.viewerConnected)}
        ${select('viewerQuality', t('streamQuality'), ['auto', 0, 1, 2, 3].map((q, i) =>
          [q, t(['automatic', 'qualityLow', 'qualityMed', 'qualityHigh', 'qualityMax'][i])]), state.viewerQualityMode)}
        ${select('viewerFps', t('streamFps'), [0, 8, 15, 24, 30].map(fps => [fps, fps ? `${fps} FPS` : `FPS ${t('automatic')}`]), state.viewerFpsTarget)}
        ${select('viewerInputMode', t('inputMode'), ['mouse', 'touch', 'both'].map((mode, i) =>
          [mode, t(['modeMouse', 'modeTouch', 'modeBoth'][i])]), state.viewerInputMode)}
        <span class="pill ltr" id="viewerStats"></span>
      </div><div class="tb-group">
        ${btn('viewerViewOnly', t('viewOnly'), state.viewerOwnerViewOnly || (state.viewerOpen && !state.viewerConnected), state.viewerViewOnly)}
        ${[2, 4, 1, 8].map((bit, i) => btn(`viewerMod${bit}`, ['Ctrl', 'Alt', 'Shift', 'Win'][i], !canControl, !!(state.viewerMods & bit))).join('')}
        ${btn('viewerAltTab', 'Alt+Tab', !canControl)}
        ${btn('viewerSas', 'Ctrl+Alt+Del', !trustedControl)}
        ${btn('viewerLockNow', 'Win+L', !trustedControl)}
        ${btn('viewerClipboard', t('clipboard'), !state.viewerConnected || !state.viewerTrusted, state.viewerClipboard)}
        ${btn('viewerAudio', t('viewerAudio'), !state.viewerConnected, state.viewerAudio)}
        ${btn('viewerPrivacy', t('blankPc'), !trustedControl || state.viewerPrivacyUnsupported, state.viewerPrivacy)}
        ${btn('viewerLockOnEnd', t('lockOnEnd'), !trustedControl, state.viewerLockOnEnd)}
        ${btn('viewerScreenshot', t('remoteScreenshot'), !state.viewerConnected || state.viewerLocked)}
        ${btn('viewerRestart', t('restartPc'), !canRestart, null, 'danger')}
        ${btn('viewerShutdown', t('shutDownPc'), !canRestart, null, 'danger')}
        ${btn('viewerFiles', t('viewerFilesLabel'), !state.viewerConnected, drawer === 'files')}
        ${btn('viewerChat', t('remoteChat'), !state.viewerConnected, drawer === 'chat')}
        ${btn('viewerHistory', t('sessionHistory'), !state.selectedServerId, drawer === 'history')}
      </div></div>
      <div class="viewer-stage" id="viewerStage">
        <canvas id="remoteCanvas" class="viewer-canvas" width="1280" height="720"></canvas>
        <span id="viewerCursor" class="viewer-cursor" hidden></span>
        <textarea id="remoteKeyboard" class="viewer-keyboard" aria-label="${esc(t('remoteKeyboard'))}" autocomplete="off" spellcheck="false"></textarea>
        <div class="viewer-overlay ${state.viewerLocked || (state.viewerOpen && !state.viewerConnected) ? '' : 'hidden'}">
          <div class="locked-card"><div class="card-title">${esc(t(state.viewerLocked ? 'lockedTitle' : state.viewerStatus))}</div>
            ${state.viewerLocked ? `<div class="card-sub">${esc(t('rdpPinnedUnavailable'))}</div>` : ''}
          </div>
        </div>
        ${drawer ? `<aside class="card viewer-drawer">
          <div class="card-head"><strong>${esc(t({ files: 'viewerFilesLabel', chat: 'remoteChat', history: 'sessionHistory' }[drawer]))}</strong>
            ${btn('viewerCloseDrawer', '×')}</div>
          ${drawer === 'files' ? renderViewerFiles() : drawer === 'history' ? renderHistory(state.viewerHistory, false) : `
            <div id="viewerMessages" class="viewer-messages" aria-live="polite">${state.viewerMessages.map(renderChatLine).join('')}</div>
            <form id="viewerChatForm" class="row-actions"><input id="viewerChatText" class="input" dir="auto" aria-label="${esc(t('remoteChat'))}" maxlength="500"
              ${state.viewerConnected ? '' : 'disabled'}><button class="btn primary sm" ${state.viewerConnected ? '' : 'disabled'}>${esc(t('sendChat'))}</button></form>`}
        </aside>` : ''}
        <div aria-live="polite" id="viewerChatBanner" class="viewer-chat-banner" ${drawer === 'chat' || !state.viewerBanner ? 'hidden' : ''}>${esc(state.viewerBanner)}</div>
      </div></div>`;
    wireViewerControls(drawer);
    wireCanvasInput(document.getElementById('remoteCanvas'), document.getElementById('remoteKeyboard'));
    paintViewerFrame();
    updateViewerStats();
  }

  const byId = (id) => document.getElementById(id);
  const viewerError = () => toast(t('viewerActionFailed'), true);
  const viewerAction = (action) => async (event) => { try { await action(event); } catch { viewerError(); } };

  function wireViewerControls(drawer) {
    const click = (id, run) => { byId(id).onclick = viewerAction(run); };
    const control = (id, op, args, updated) => click(id, async () => {
      const button = byId(id);
      button.disabled = true;
      try {
        const result = await viewerRpc('client.desktopControl', { op, ...args() });
        if (updated) updated(result);
      } finally {
        if (button.isConnected) button.disabled = false;
      }
    });
    byId('viewerServer').onchange = (event) => {
      state.selectedServerId = event.target.value;
      state.viewerDrawer = '';
      initClientViewer();
    };
    click('viewerConnection', state.viewerOpen ? stopRemoteStream : startRemoteStream);
    byId('viewerMonitor').onchange = viewerAction(async (event) => {
      const monitor = Number(event.target.value);
      try {
        if (state.viewerConnected) await viewerRpc('client.desktopControl', { op: 'monitor', monitor });
        state.viewerMonitor = monitor;
      } finally { event.target.value = state.viewerMonitor; }
    });
    byId('viewerQuality').onchange = viewerAction(async (event) => {
      const mode = event.target.value;
      const previous = state.viewerQualityMode;
      state.viewerQualityMode = mode;
      try {
        await setViewerQuality(mode === 'auto' ? state.viewerQuality : Number(mode), state.viewerFpsTarget);
      } catch (error) {
        state.viewerQualityMode = previous;
        throw error;
      } finally { event.target.value = state.viewerQualityMode; }
    });
    byId('viewerFps').onchange = viewerAction(async (event) => {
      try { await setViewerQuality(state.viewerQuality, Number(event.target.value)); }
      finally { event.target.value = state.viewerFpsTarget; }
    });
    byId('viewerInputMode').onchange = (event) => { state.viewerInputMode = event.target.value; };
    click('viewerViewOnly', async () => {
      const enabled = !state.viewerViewOnly;
      if (state.viewerConnected) await viewerRpc('client.desktopControl', { op: 'viewOnly', enabled });
      state.viewerViewOnly = enabled;
      state.viewerMods = 0;
      renderMain();
    });
    for (const bit of [1, 2, 4, 8]) byId(`viewerMod${bit}`).onclick = (event) => {
      state.viewerMods ^= bit;
      event.target.classList.toggle('gold', !!(state.viewerMods & bit));
      event.target.setAttribute('aria-pressed', !!(state.viewerMods & bit));
      byId('remoteKeyboard').focus({ preventScroll: true });
    };
    click('viewerAltTab', () => sendRemoteInput([{ op: 'key', key: 9, mod: 4 }]));
    control('viewerSas', 'sas', () => ({}));
    control('viewerLockNow', 'lockNow', () => ({}));
    control('viewerClipboard', 'clipboard', () => ({ enabled: !state.viewerClipboard }), (result) => {
      state.viewerClipboard = result.clipboardEnabled;
      renderMain();
    });
    click('viewerAudio', async () => {
      const { enabled } = await viewerRpc('client.desktopAudio', { enabled: !state.viewerAudio });
      state.viewerAudio = enabled;
      renderMain();
    });
    control('viewerPrivacy', 'privacy', () => ({ enabled: !state.viewerPrivacy }));
    control('viewerLockOnEnd', 'lockOnEnd', () => ({ enabled: !state.viewerLockOnEnd }), (result) => {
      state.viewerLockOnEnd = result.lockOnEnd;
      renderMain();
    });
    control('viewerRestart', 'restart', () => ({ confirm: true }), (result) => {
      if (!result.cancelled) toast(t('viewerRestarting'));
    });
    control('viewerShutdown', 'shutdown', () => ({ confirm: true }), (result) => {
      if (!result.cancelled) toast(t('viewerShuttingDown'));
    });
    click('viewerScreenshot', async () => {
      await viewerRpc('client.desktopScreenshot');
      toast(t('screenshotSaved'));
    });
    click('viewerFiles', async () => {
      state.viewerDrawer = drawer === 'files' ? '' : 'files';
      renderMain();
      if (state.viewerDrawer === 'files') await loadViewerFiles();
    });
    click('viewerChat', () => {
      state.viewerDrawer = drawer === 'chat' ? '' : 'chat';
      state.viewerBanner = '';
      renderMain();
      byId('viewerChatText')?.focus();
    });
    click('viewerHistory', async () => {
      state.viewerDrawer = drawer === 'history' ? '' : 'history';
      renderMain();
      if (state.viewerDrawer === 'history') {
        state.viewerHistory = await viewerRpc('client.desktopHistory');
        if (state.viewerDrawer === 'history') renderMain();
      }
    });
    if (drawer) click('viewerCloseDrawer', () => { state.viewerDrawer = ''; renderMain(); });
    if (drawer === 'files') wireViewerFiles();
    if (drawer === 'chat') byId('viewerChatForm').onsubmit = viewerAction(async (event) => {
      event.preventDefault();
      const field = byId('viewerChatText');
      const text = field.value.trim();
      if (!text || text.length > 500) return;
      await viewerRpc('client.desktopControl', { op: 'chat', text });
      if (field.value.trim() === text) field.value = '';
      addViewerChat(text, true);
    });
  }

  let qualityChange = Promise.resolve();
  function setViewerQuality(quality, fps) {
    const sessionId = state.viewerSessionId;
    const update = qualityChange.catch(() => {}).then(async () => {
      if (sessionId !== state.viewerSessionId) return;
      if (state.viewerConnected) await viewerRpc('client.desktopControl', { op: 'quality', quality, fps });
      if (sessionId !== state.viewerSessionId) return;
      state.viewerQuality = quality;
      state.viewerFpsTarget = fps;
    });
    qualityChange = update;
    return update;
  }

  async function startRemoteStream() {
    if (!state.selectedServerId || state.viewerOpen) return;
    state.viewerOpen = true;
    state.viewerAudio = false;
    state.viewerStatus = 'viewerConnecting';
    state.viewerMessages = [];
    state.viewerBanner = '';
    renderMain();
    try {
      await viewerRpc('client.streamStart', {
        monitor: state.viewerMonitor, quality: state.viewerQuality, fps: state.viewerFpsTarget, viewOnly: state.viewerViewOnly,
      });
    } catch (error) {
      clearRemoteViewer();
      throw error;
    }
  }

  function clearRemoteViewer() {
    state.viewerOpen = false;
    resetViewerConnection();
    renderSidebar();
    if (state.tab === 'client-viewer') renderMain();
  }

  function resetViewerConnection() {
    state.viewerSessionId = '';
    state.viewerConnected = state.viewerLocked = state.viewerClipboard = state.viewerTrusted = false;
    state.viewerOwnerViewOnly = state.viewerPrivacy = state.viewerPrivacyUnsupported = state.viewerLockOnEnd = false;
    state.viewerFps = state.viewerRtt = state.viewerBitrate = state.viewerMods = 0;
    state.viewerWidth = state.viewerHeight = 0;
    viewerImage = latestJpeg = null;
  }

  async function stopRemoteStream() {
    if (!state.viewerOpen) return;
    try { await viewerRpc('client.streamStop'); }
    finally { clearRemoteViewer(); }
  }

  function viewerCanUpload() {
    return state.viewerConnected && !state.viewerViewOnly && state.viewerRoots.some((root) =>
      root.id === state.viewerRoot && root.writable && (!root.volume || state.viewerTrusted));
  }

  function viewerDestination() { return { remoteRoot: state.viewerRoot, remoteFolder: state.viewerPath }; }

  function renderViewerFiles() {
    const canReceive = state.viewerConnected && state.viewerSelected;
    return `<div class="stack">
      ${viewerSelect('viewerRoot', t('remotePane'), state.viewerRoots.map(root => [root.id, root.label || root.id]), state.viewerRoot)}
      <div class="row-actions">${viewerButton('viewerFolderUp', t('parentFolder'), !state.viewerPath)}
        <bdi class="viewer-folder-path">${esc(state.viewerPath || '/')}</bdi></div>
      <div class="viewer-file-list">${state.viewerFiles.map((item, i) => `<button class="btn sm ${state.viewerSelected === item ? 'gold' : ''}"
        data-viewer-file="${i}" type="button"><bdi>${item.kind === 'folder' ? '📁 ' : ''}${esc(item.name)}</bdi></button>`).join('') || esc(t('noFiles'))}
        ${state.viewerNextPage !== null ? viewerButton('viewerMoreFiles', t('loadMoreFiles')) : ''}</div>
      <div class="row-actions">
        ${viewerButton('viewerUpload', t('sendToPc'), !viewerCanUpload(), null, 'primary')}
        ${viewerButton('viewerReceive', t('receiveFromPc'), !canReceive)}
        ${viewerButton('viewerCopyFile', t('copyRemoteFile'), !canReceive || !state.viewerClipboard)}
      </div><div id="viewerTransferList" class="list-stack"></div>
    </div>`;
  }

  async function loadViewerFiles(cursor = 0) {
    const serverId = state.selectedServerId;
    if (cursor === 0) {
      const info = await viewerRpc('client.remoteInfo');
      if (state.selectedServerId !== serverId || !state.viewerConnected) return;
      state.viewerRoots = info.roots || [];
      if (!state.viewerRoots.some((root) => root.id === state.viewerRoot)) {
        state.viewerRoot = state.viewerRoots.find((root) => root.writable)?.id || state.viewerRoots[0]?.id || '';
        state.viewerPath = '';
      }
      state.viewerFiles = [];
      state.viewerSelected = state.viewerNextPage = null;
    }
    const root = state.viewerRoot;
    const path = state.viewerPath;
    if (root) {
      const result = await viewerRpc('client.remoteList', { root, path, cursor });
      if (state.selectedServerId !== serverId || state.viewerRoot !== root || state.viewerPath !== path) return;
      state.viewerFiles = state.viewerFiles.concat(result.items || []);
      state.viewerNextPage = Number.isSafeInteger(result.nextCursor) && result.hasMore ? result.nextCursor : null;
    }
    if (state.tab === 'client-viewer' && state.viewerDrawer === 'files') renderMain();
  }

  function wireViewerFiles() {
    const more = byId('viewerMoreFiles');
    if (more) more.onclick = viewerAction(async () => {
      more.disabled = true;
      try { await loadViewerFiles(state.viewerNextPage); }
      finally { more.disabled = false; }
    });
    byId('viewerRoot').onchange = viewerAction(async (event) => {
      state.viewerRoot = event.target.value;
      state.viewerPath = '';
      await loadViewerFiles();
    });
    byId('viewerFolderUp').onclick = viewerAction(async () => {
      state.viewerPath = state.viewerPath.split('/').slice(0, -1).join('/');
      await loadViewerFiles();
    });
    document.querySelectorAll('[data-viewer-file]').forEach((button) => {
      button.onclick = viewerAction(async () => {
        const entry = state.viewerFiles[Number(button.dataset.viewerFile)];
        if (entry.kind === 'folder') {
          state.viewerPath = entry.path;
          await loadViewerFiles();
        } else {
          state.viewerSelected = entry;
          renderMain();
        }
      });
    });
    byId('viewerUpload').onclick = viewerAction(() => viewerRpc('client.viewerQueue', viewerDestination()));
    const selectedFile = () => ({
      remoteRoot: state.viewerRoot,
      remotePath: state.viewerSelected.path,
      fileName: state.viewerSelected.name,
    });
    byId('viewerReceive').onclick = viewerAction(() => viewerRpc('client.viewerReceive', selectedFile()));
    byId('viewerCopyFile').onclick = viewerAction(async () => {
      await viewerRpc('client.viewerCopyFile', selectedFile());
      toast(t('fileCopied'));
    });
    updateViewerTransfers();
  }

  function updateViewerTransfers() {
    const list = byId('viewerTransferList');
    if (!list) return;
    const jobs = [...state.viewerTransfers.values()].filter((job) => job.serverId === state.selectedServerId).slice(-20).reverse();
    list.innerHTML = jobs.map(({ progress: job }) => `<div class="row-item viewer-transfer">
      <div><bdi>${esc(job.name)}</bdi><div class="row-sub">${esc(t(`transfer_${job.status}`))} · ${esc(fmtBytes(job.transferredBytes))} / ${esc(fmtBytes(job.totalBytes))}</div>
        <progress max="${job.totalBytes || 1}" value="${job.status === 'completed' ? job.totalBytes || 1 : job.transferredBytes}"></progress></div>
      ${job.status === 'paused' ? `<button class="btn sm" data-resume-viewer="${esc(job.id)}" ${state.viewerConnected &&
        (job.direction !== 'upload' || viewerCanUpload()) ? '' : 'disabled'}>${esc(t('resumeTransfer'))}</button>` :
        ['active', 'queued'].includes(job.status) ? `<button class="btn sm" data-pause-viewer="${esc(job.id)}">${esc(t('pauseTransfer'))}</button>` : ''}
    </div>`).join('');
    list.querySelectorAll('[data-resume-viewer]').forEach((button) => {
      button.onclick = viewerAction(() => viewerRpc('client.viewerResume', { id: button.dataset.resumeViewer }));
    });
    list.querySelectorAll('[data-pause-viewer]').forEach((button) => {
      button.onclick = viewerAction(() => rpc('client.cancelTransfer', { id: button.dataset.pauseViewer }));
    });
  }

  function renderChatLine({ text, local }) {
    return `<div class="viewer-message ${local ? 'local' : ''}"><bdi>${esc(text)}</bdi></div>`;
  }

  function addViewerChat(text, local) {
    if (typeof text !== 'string' || text.length > 500) return;
    const message = { text, local };
    state.viewerMessages.push(message);
    if (state.viewerMessages.length > 50) state.viewerMessages.shift();
    const messages = byId('viewerMessages');
    if (messages) {
      messages.insertAdjacentHTML('beforeend', renderChatLine(message));
      if (messages.children.length > 50) messages.firstElementChild.remove();
      messages.scrollTop = messages.scrollHeight;
    } else if (!local) {
      state.viewerBanner = text;
      const banner = byId('viewerChatBanner');
      if (banner) { banner.textContent = text; banner.hidden = false; }
    }
  }

  let queuedInputs = [];
  let sendingInputs = false;
  async function sendRemoteInput(events) {
    if (!state.viewerConnected || state.viewerViewOnly || state.viewerLocked) return;
    if (queuedInputs.length + events.length > 64) {
      queuedInputs = queuedInputs.filter((item) => item.event.op !== 'move');
      if (queuedInputs.length + events.length > 64) return;
    }
    for (const event of events) queuedInputs.push({ event, session: state.viewerSessionId });
    if (sendingInputs) return;
    sendingInputs = true;
    try {
      while (queuedInputs.length) {
        const batch = queuedInputs.splice(0, 8).filter((item) => item.session === state.viewerSessionId);
        if (batch.length && state.viewerConnected && !state.viewerViewOnly && !state.viewerLocked)
          await viewerRpc('client.input', { events: batch.map((item) => item.event) });
      }
    } catch { queuedInputs = []; }
    finally { sendingInputs = false; }
  }

  function wireCanvasInput(canvas, keyboard) {
    let lastMove = 0;
    let previousX;
    let previousY;
    const dragging = new Set();
    const bounded = (value) => Math.max(0, Math.min(1, value));
    function move(event) {
      const rect = canvas.getBoundingClientRect();
      if (state.viewerInputMode === 'mouse') {
        if (previousX !== undefined) {
          state.viewerCursorX = bounded(state.viewerCursorX + (event.clientX - previousX) / rect.width);
          state.viewerCursorY = bounded(state.viewerCursorY + (event.clientY - previousY) / rect.height);
        }
        previousX = event.clientX;
        previousY = event.clientY;
      } else {
        state.viewerCursorX = bounded((event.clientX - rect.left) / rect.width);
        state.viewerCursorY = bounded((event.clientY - rect.top) / rect.height);
      }
      positionViewerCursor();
      return { op: 'move', x: state.viewerCursorX, y: state.viewerCursorY };
    }
    canvas.onpointermove = (event) => {
      if (!state.viewerConnected || performance.now() - lastMove < 25) return;
      lastMove = performance.now();
      sendRemoteInput([move(event)]);
    };
    canvas.onpointerdown = (event) => {
      if (event.button !== 0 && event.button !== 2) return;
      event.preventDefault();
      canvas.setPointerCapture(event.pointerId);
      keyboard.focus({ preventScroll: true });
      const button = event.button === 2 ? 'right' : 'left';
      dragging.add(button);
      sendRemoteInput([move(event), { op: `${button}-down` }]);
    };
    canvas.onpointerup = (event) => {
      const button = event.button === 2 ? 'right' : 'left';
      if (dragging.delete(button)) sendRemoteInput([{ op: `${button}-up` }]);
    };
    canvas.onlostpointercapture = () => {
      sendRemoteInput([...dragging].map((button) => ({ op: `${button}-up` })));
      dragging.clear();
    };
    canvas.oncontextmenu = (event) => event.preventDefault();
    canvas.onwheel = (event) => {
      event.preventDefault();
      sendRemoteInput([{ op: 'wheel', delta: event.deltaY < 0 ? 1 : -1 }]);
    };
    keyboard.onfocus = () => viewerRpc('client.viewerFocus', { focused: true }).catch(() => {});
    keyboard.onblur = () => viewerRpc('client.viewerFocus', { focused: false }).catch(() => {});
    keyboard.oncompositionend = (event) => {
      if (event.data) sendUnicode(event.data);
      keyboard.value = '';
    };
    keyboard.onbeforeinput = (event) => {
      if (event.isComposing || event.inputType === 'insertCompositionText') return;
      event.preventDefault();
      if (event.inputType === 'insertText' && event.data) sendUnicode(event.data);
      keyboard.value = '';
    };
    keyboard.onkeydown = (event) => {
      if (!state.viewerConnected || state.viewerViewOnly || state.viewerLocked || event.isComposing || event.keyCode === 229) return;
      const mod = (event.shiftKey ? 1 : 0) | (event.ctrlKey ? 2 : 0) | (event.altKey ? 4 : 0) | (event.metaKey ? 8 : 0) | state.viewerMods;
      const key = event.keyCode;
      if ([16, 17, 18].includes(key)) return;
      if (key === 86 && mod === 2) {
        event.preventDefault();
        viewerAction(async () => {
          if (state.viewerClipboard && !state.viewerRoots.length) await loadViewerFiles();
          await viewerRpc('client.viewerPaste', viewerDestination());
        })();
        return;
      }
      if (key === 76 && (mod & 8)) {
        event.preventDefault();
        if (state.viewerTrusted) viewerRpc('client.desktopControl', { op: 'lockNow' }).catch(viewerError);
        return;
      }
      if (key === 46 && (mod & 6) === 6) {
        event.preventDefault();
        if (state.viewerTrusted && !state.viewerViewOnly) viewerRpc('client.desktopControl', { op: 'sas' }).catch(viewerError);
        return;
      }
      if (event.key.length === 1 && !(mod & 14) && !state.viewerMods && !/^Numpad/.test(event.code)) return;
      if (!key || event.key === 'Dead' || event.key === 'Process') return;
      event.preventDefault();
      if (!event.repeat || ![20, 91, 92, 93, 44].includes(key)) sendRemoteInput([{ op: 'key', key, mod }]);
    };
    const stage = byId('viewerStage');
    stage.ondragover = (event) => {
      if (!event.dataTransfer.types.includes('Files')) return;
      event.preventDefault();
      const canDrop = state.viewerConnected && !state.viewerViewOnly && (!state.viewerRoots.length || viewerCanUpload());
      event.dataTransfer.dropEffect = canDrop ? 'copy' : 'none';
      stage.classList.toggle('viewer-drop', canDrop);
    };
    stage.ondragleave = () => stage.classList.remove('viewer-drop');
    stage.ondrop = viewerAction(async (event) => {
      event.preventDefault();
      stage.classList.remove('viewer-drop');
      const files = Array.from(event.dataTransfer.files);
      if (!files.length || !state.viewerConnected || state.viewerViewOnly) return;
      if (!state.viewerRoots.length) await loadViewerFiles();
      if (!viewerCanUpload()) throw new Error();
      await viewerRpc('client.viewerDrop', viewerDestination(), files);
    });
  }

  function sendUnicode(value) {
    let chunk = '';
    const events = [];
    for (const character of value) {
      if (chunk.length + character.length > 400) {
        events.push({ op: 'text', text: chunk });
        chunk = '';
      }
      chunk += character;
    }
    if (chunk) events.push({ op: 'text', text: chunk });
    if (events.length <= 16) sendRemoteInput(events);
  }

  let viewerImage = null;
  let latestJpeg = null;
  let decodingJpeg = false;
  function queueViewerFrame(frame) {
    latestJpeg = frame;
    if (decodingJpeg) return;
    const next = () => {
      const pending = latestJpeg;
      latestJpeg = null;
      if (!pending) { decodingJpeg = false; return; }
      decodingJpeg = true;
      const image = new Image();
      image.onload = () => {
        if (state.viewerSessionId === pending.sessionId && !state.viewerLocked &&
            (!pending.width || (pending.width === state.viewerWidth && pending.height === state.viewerHeight))) {
          viewerImage = image;
          paintViewerFrame();
        }
        next();
      };
      image.onerror = next;
      image.src = 'data:image/jpeg;base64,' + pending.base64Jpeg;
    };
    next();
  }

  function paintViewerFrame() {
    const canvas = byId('remoteCanvas');
    if (!canvas) return;
    const width = state.viewerWidth || viewerImage?.naturalWidth || 1280;
    const height = state.viewerHeight || viewerImage?.naturalHeight || 720;
    const stage = byId('viewerStage');
    const scale = Math.min(stage.clientWidth / width, stage.clientHeight / height, 1);
    canvas.style.width = `${Math.floor(width * scale)}px`;
    canvas.style.height = `${Math.floor(height * scale)}px`;
    positionViewerCursor();
    if (!viewerImage || state.viewerLocked) return;
    if (canvas.width !== viewerImage.naturalWidth || canvas.height !== viewerImage.naturalHeight) {
      canvas.width = viewerImage.naturalWidth;
      canvas.height = viewerImage.naturalHeight;
    }
    canvas.getContext('2d').drawImage(viewerImage, 0, 0);
  }

  function positionViewerCursor() {
    const cursor = byId('viewerCursor');
    const canvas = byId('remoteCanvas');
    if (!cursor || !canvas) return;
    cursor.hidden = !state.viewerConnected || state.viewerViewOnly || state.viewerLocked || !viewerImage;
    cursor.style.left = `${canvas.offsetLeft + canvas.clientWidth * state.viewerCursorX}px`;
    cursor.style.top = `${canvas.offsetTop + canvas.clientHeight * state.viewerCursorY}px`;
  }

  function updateViewerStats() {
    const pill = byId('viewerStats');
    if (!pill) return;
    pill.hidden = !state.viewerConnected;
    pill.textContent = `${state.viewerFps} FPS · ${state.viewerRtt} ms · ${(state.viewerBitrate / 1_000_000).toFixed(1)} Mb/s`;
  }

  let adaptiveSamples = 0;
  let adjustingQuality = false;
  async function adaptViewerQuality() {
    if (adjustingQuality || state.viewerQualityMode !== 'auto' || state.viewerLocked || !state.viewerFps) return;
    const direction = state.viewerRtt > 180 ? -1 : state.viewerRtt < 80 ? 1 : 0;
    adaptiveSamples = direction && Math.sign(adaptiveSamples) === direction ? adaptiveSamples + direction : direction;
    if (adaptiveSamples > -2 && adaptiveSamples < 4) return;
    adaptiveSamples = 0;
    const quality = Math.min(3, Math.max(0, state.viewerQuality + direction));
    if (quality === state.viewerQuality) return;
    adjustingQuality = true;
    try { await setViewerQuality(quality, state.viewerFpsTarget); }
    catch { }
    finally { adjustingQuality = false; }
  }

  // ---- 6. Client Dual-Pane Files, Media Preview & Queue ----
  async function initClientFiles() {
    if (!state.selectedServerId && state.servers.length > 0) {
      const paired = state.servers.find((s) => s.deviceId);
      if (paired) state.selectedServerId = paired.id;
    }
    if (state.filesServerId !== state.selectedServerId) {
      state.remoteRoot = state.remotePath = '';
      state.filesServerId = state.selectedServerId;
    }
    try {
      state.localRoots = await rpc('client.localRoots');
      if (!state.localPath && state.localRoots.quick?.length) state.localPath = state.localRoots.quick[0].path;
      if (state.localPath) state.localItems = await rpc('client.localList', { path: state.localPath });
    } catch {}

    if (state.selectedServerId) {
      try {
        const info = await rpc('client.remoteInfo', { serverId: state.selectedServerId });
        state.remoteRoots = info.roots || [];
        if (!state.remoteRoot && state.remoteRoots.length) state.remoteRoot = state.remoteRoots[0].id;
        if (state.remoteRoot) {
          const page = await rpc('client.remoteList', {
            serverId: state.selectedServerId, root: state.remoteRoot, path: state.remotePath, kind: state.remoteKind, q: '',
          });
          state.remoteItems = page.items || [];
        }
      } catch (e) { toast(e.message, true); }
    }
    renderMain();
  }

  function renderClientFiles(main) {
    const pairedServers = state.servers.filter((s) => s.deviceId);
    const preview = state.previewItem;
    const proxyUrl = preview && state.selectedServerId
      ? `/proxy/media?serverId=${encodeURIComponent(state.selectedServerId)}&root=${encodeURIComponent(preview.root)}&path=${encodeURIComponent(preview.path)}`
      : '';

    main.innerHTML = `
      <div class="files-shell">
        <div class="dual-panes">
          <!-- Remote Pane -->
          <div class="pane">
            <div class="pane-head">
              <div style="display:flex;justify-content:space-between;align-items:center;gap:6px">
                <strong>${esc(t('remotePane'))}</strong>
                <select class="input" id="filesServerSel" style="height:28px">
                  ${pairedServers.length === 0 ? `<option value="">—</option>` : pairedServers.map((s) =>
                    `<option value="${esc(s.id)}" ${s.id === state.selectedServerId ? 'selected' : ''}>${esc(s.name || s.host)}</option>`).join('')}
                </select>
              </div>
              <div style="display:flex;gap:5px;overflow-x:auto">
                ${state.remoteRoots.map((r) => `
                  <button class="btn sm ${r.id === state.remoteRoot ? 'primary' : ''}" data-rem-root="${esc(r.id)}" type="button">${esc(r.label)}</button>
                `).join('')}
              </div>
              <div style="display:flex;gap:6px;align-items:center">
                <button class="btn sm" id="btnRemUp" type="button">↑</button>
                <div class="input ltr" style="flex:1;display:flex;align-items:center;height:28px;overflow:hidden">/${esc(state.remotePath)}</div>
                <button class="btn sm" id="btnRemMkdir" type="button">+ ${esc(t('newFolder'))}</button>
              </div>
            </div>
            <div class="pane-list" id="remoteFileList">
              ${state.remoteItems.length === 0 ? `<div class="empty-box">Empty</div>` : state.remoteItems.map((it, idx) => `
                <div class="file-row ${state.selectedRemote?.path === it.path ? 'selected' : ''}" data-rem-idx="${idx}">
                  <span>${it.kind === 'folder' ? '📁' : it.kind === 'video' ? '🎬' : it.kind === 'image' ? '🖼' : it.kind === 'audio' ? '🎵' : '📄'}</span>
                  <div style="min-width:0">
                    <div style="font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${esc(it.name)}</div>
                    <div class="row-sub ltr">${it.kind === 'folder' ? 'Folder' : esc(fmtBytes(it.size || 0))}</div>
                  </div>
                  <span class="pill">${esc(it.extension || it.kind)}</span>
                </div>`).join('')}
            </div>
          </div>

          <!-- Center Transfer Bridge -->
          <div class="bridge-col">
            <button class="bridge-btn" id="btnUploadSelected" type="button" title="Upload">↑<span>${esc(t('uploadBtn'))}</span></button>
            <button class="bridge-btn" id="btnDownloadSelected" type="button" title="Download">↓<span>${esc(t('downloadBtn'))}</span></button>
            <button class="bridge-btn" id="btnTrashSelected" type="button" title="Trash">🗑<span>Trash</span></button>
          </div>

          <!-- Local Pane -->
          <div class="pane">
            <div class="pane-head">
              <div style="display:flex;justify-content:space-between;align-items:center">
                <strong>${esc(t('localPane'))}</strong>
                <button class="btn sm" id="btnPickUploadFiles" type="button">+ Files</button>
              </div>
              <div style="display:flex;gap:5px;overflow-x:auto">
                ${(state.localRoots.quick || []).map((q) => `
                  <button class="btn sm ${q.path === state.localPath ? 'primary' : ''}" data-loc-root="${esc(q.path)}" type="button">${esc(q.name)}</button>
                `).join('')}
                ${(state.localRoots.drives || []).map((d) => `
                  <button class="btn sm ${d.path === state.localPath ? 'primary' : ''}" data-loc-root="${esc(d.path)}" type="button">${esc(d.name)}</button>
                `).join('')}
              </div>
              <div style="display:flex;gap:6px;align-items:center">
                <button class="btn sm" id="btnLocUp" type="button">↑</button>
                <div class="input ltr" style="flex:1;display:flex;align-items:center;height:28px;overflow:hidden">${esc(state.localPath)}</div>
              </div>
            </div>
            <div class="pane-list" id="localFileList">
              ${state.localItems.map((it, idx) => `
                <div class="file-row ${state.selectedLocal?.fullPath === it.fullPath ? 'selected' : ''}" data-loc-idx="${idx}">
                  <span>${it.isDirectory ? '📁' : '📄'}</span>
                  <div style="min-width:0">
                    <div style="font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${esc(it.name)}</div>
                    <div class="row-sub ltr">${it.isDirectory ? 'Folder' : esc(fmtBytes(it.size))}</div>
                  </div>
                  <span></span>
                </div>`).join('')}
            </div>
          </div>

          <!-- Inline Authenticated Media Preview -->
          <div class="preview-col">
            <strong>${esc(t('previewPane'))}</strong>
            ${!preview ? `<div class="empty-box">Select a remote image, video, audio, or text file</div>` : `
              <div class="row-title">${esc(preview.name)}</div>
              <div class="row-sub ltr">${esc(fmtBytes(preview.size || 0))}</div>
              ${preview.kind === 'image' ? `<img src="${esc(proxyUrl)}" style="width:100%;border-radius:10px;border:1px solid var(--line)">` : ''}
              ${preview.kind === 'video' ? `<video src="${esc(proxyUrl)}" controls style="width:100%;border-radius:10px;background:#000"></video>` : ''}
              ${preview.kind === 'audio' ? `<audio src="${esc(proxyUrl)}" controls style="width:100%"></audio>` : ''}
              ${preview.kind === 'text' ? `<pre class="input ltr" style="height:260px;overflow:auto;padding:8px;white-space:pre-wrap">${esc(state.previewText)}</pre>` : ''}
            `}
          </div>
        </div>

        <!-- Bottom Transfer Queue -->
        <div class="queue-dock">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <strong>${esc(t('transferQueue'))}</strong>
            <span class="pill">${state.clientTransfers.length}</span>
          </div>
          ${state.clientTransfers.length === 0 ? `<div class="row-sub">${esc(t('noTransfers'))}</div>` : state.clientTransfers.slice(0, 4).map((tr) => {
            const pct = tr.totalBytes > 0 ? Math.round((tr.transferredBytes / tr.totalBytes) * 100) : 0;
            return `
              <div style="display:grid;grid-template-columns:1fr 120px 80px;gap:8px;align-items:center;font-size:12px">
                <span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${esc(tr.direction)} · ${esc(tr.name)}</span>
                <div class="bar-track"><div class="bar-fill ${tr.status === 'completed' ? '' : 'sky'}" style="width:${pct}%"></div></div>
                <span class="ltr">${pct}% · ${esc(tr.status)}</span>
              </div>`;
          }).join('')}
        </div>
      </div>
    `;

    document.getElementById('filesServerSel').onchange = (e) => { state.selectedServerId = e.target.value; state.remoteRoot = ''; state.remotePath = ''; initClientFiles(); };
    main.querySelectorAll('[data-rem-root]').forEach((b) => {
      b.onclick = () => { state.remoteRoot = b.dataset.remRoot; state.remotePath = ''; initClientFiles(); };
    });
    document.getElementById('btnRemUp').onclick = () => {
      const parts = state.remotePath.split('/').filter(Boolean);
      parts.pop();
      state.remotePath = parts.join('/');
      initClientFiles();
    };
    document.getElementById('btnRemMkdir').onclick = async () => {
      const name = prompt(t('newFolder'));
      if (!name) return;
      try {
        await rpc('client.remoteMutate', { serverId: state.selectedServerId, op: 'mkdir', body: { root: state.remoteRoot, path: state.remotePath, name } });
        initClientFiles();
      } catch (e) { toast(e.message, true); }
    };
    main.querySelectorAll('[data-rem-idx]').forEach((row) => {
      const item = state.remoteItems[Number(row.dataset.remIdx)];
      row.onclick = async () => {
        state.selectedRemote = item;
        if (item.kind !== 'folder') {
          state.previewItem = item;
          if (item.kind === 'text') {
            try {
              const txt = await rpc('client.remoteText', { serverId: state.selectedServerId, root: item.root, path: item.path });
              state.previewText = txt.value || '';
            } catch { state.previewText = ''; }
          }
        }
        renderMain();
      };
      row.ondblclick = () => {
        if (item.kind === 'folder') { state.remotePath = item.path; initClientFiles(); }
      };
    });

    main.querySelectorAll('[data-loc-root]').forEach((b) => {
      b.onclick = () => { state.localPath = b.dataset.locRoot; initClientFiles(); };
    });
    document.getElementById('btnLocUp').onclick = () => {
      if (!state.localPath) return;
      const idx = state.localPath.replace(/\\+$/, '').lastIndexOf('\\');
      if (idx > 1) { state.localPath = state.localPath.slice(0, idx + 1); initClientFiles(); }
    };
    main.querySelectorAll('[data-loc-idx]').forEach((row) => {
      const item = state.localItems[Number(row.dataset.locIdx)];
      row.onclick = () => { state.selectedLocal = item; renderMain(); };
      row.ondblclick = () => { if (item.isDirectory) { state.localPath = item.fullPath; initClientFiles(); } };
    });

    document.getElementById('btnUploadSelected').onclick = async () => {
      if (!state.selectedLocal || state.selectedLocal.isDirectory || !state.selectedServerId) return;
      try {
        await rpc('client.upload', {
          serverId: state.selectedServerId, localPath: state.selectedLocal.fullPath,
          remoteRoot: state.remoteRoot, remoteFolder: state.remotePath,
        });
        toast('Upload completed');
        initClientFiles();
      } catch (e) { toast(e.message, true); }
    };
    document.getElementById('btnPickUploadFiles').onclick = async () => {
      if (!state.selectedServerId) return;
      const res = await rpc('app.pickFiles');
      for (const f of (res.files || [])) {
        try {
          await rpc('client.upload', { serverId: state.selectedServerId, localPath: f, remoteRoot: state.remoteRoot, remoteFolder: state.remotePath });
        } catch (e) { toast(e.message, true); }
      }
      initClientFiles();
    };
    document.getElementById('btnDownloadSelected').onclick = async () => {
      if (!state.selectedRemote || state.selectedRemote.kind === 'folder' || !state.localPath) return;
      try {
        await rpc('client.download', {
          serverId: state.selectedServerId, remoteRoot: state.selectedRemote.root,
          remotePath: state.selectedRemote.path, fileName: state.selectedRemote.name, localFolder: state.localPath,
        });
        toast('Download completed (SHA-256 verified)');
        initClientFiles();
      } catch (e) { toast(e.message, true); }
    };
    document.getElementById('btnTrashSelected').onclick = async () => {
      if (!state.selectedRemote) return;
      try {
        await rpc('client.remoteMutate', {
          serverId: state.selectedServerId, op: 'trash',
          body: { root: state.selectedRemote.root, path: state.selectedRemote.path },
        });
        state.selectedRemote = null;
        initClientFiles();
      } catch (e) { toast(e.message, true); }
    };
  }

  // ---- Modals ----
  function syncApprovalModal() {
    const modal = document.getElementById('approvalModal');
    const ap = state.approvals[0] || null;
    state.activeApproval = ap;
    if (!ap) { modal.classList.add('hidden'); return; }
    modal.classList.remove('hidden');
    document.getElementById('approvalModalTitle').textContent = t('approvalTitle');
    document.getElementById('approvalModalBody').textContent = t('approvalBody');
    document.getElementById('btnApproveReject').textContent = t('reject');
    document.getElementById('btnApproveOnce').textContent = t('approveOnce');
    document.getElementById('btnApproveTrust').textContent = t('approveAndTrust');
    document.getElementById('approvalDetails').innerHTML = `
      <div class="kv"><div class="kv-k">Device</div><div class="kv-v">${esc(ap.deviceName)}</div></div>
      <div class="kv"><div class="kv-k">Fingerprint</div><div class="kv-v ltr">${esc(ap.shortFingerprint || '—')}</div></div>
    `;
  }

  async function decideActiveApproval(decision, trust = false) {
    if (!state.activeApproval) return;
    try {
      await rpc('server.approvalDecide', { id: state.activeApproval.id, decision, trust });
      state.approvals = state.approvals.filter((a) => a.id !== state.activeApproval.id);
      syncApprovalModal();
      await refreshServerDashboard();
    } catch (e) { toast(e.message, true); }
  }

  function openPairModal(serverId) {
    const srv = state.servers.find((s) => s.id === serverId);
    if (!srv) return;
    state.pairModalServerId = serverId;
    document.getElementById('pairModalHost').textContent = `https://${srv.host}:${srv.port}`;
    document.getElementById('pairCodeInput').value = '';
    document.getElementById('pairDeviceNameInput').value = state.machineName || 'Windows Laptop';
    document.getElementById('pairResultBox').className = 'hidden';
    document.getElementById('pairModal').classList.remove('hidden');
  }

  function openQrModal(title, text) {
    document.getElementById('qrModalTitle').textContent = title;
    document.getElementById('qrModalSvg').innerHTML = window.renderQrSvg(text);
    document.getElementById('qrModalCaption').textContent = text;
    document.getElementById('qrModal').classList.remove('hidden');
  }

  // ---- Real-time Host Events ----
  onHostEvent('admin-connection', (d) => {
    state.pipeConnected = Boolean(d?.connected);
    renderFooter();
    if (state.pipeConnected) refreshServerDashboard();
    else tailnetPeers = [];
    renderTailnetNotices();
    void refreshTailnetNotices();
  });

  setInterval(refreshTailnetNotices, 5000);

  onHostEvent('admin-event', (ev) => {
    if (!ev) return;
    if (ev.type === 'approval-requested' && ev.data) {
      state.approvals = [ev.data, ...state.approvals.filter((a) => a.id !== ev.data.id)];
      syncApprovalModal();
    } else if (ev.type === 'approval-resolved' && ev.data) {
      state.approvals = state.approvals.filter((a) => a.id !== ev.data.id);
      syncApprovalModal();
    } else if (ev.type === 'log-entry' && ev.data) {
      state.logs.unshift(ev.data);
      if (state.logs.length > 200) state.logs.pop();
      if (state.tab === 'server-logs') renderMain();
    } else if (ev.type === 'transfer-updated' && ev.data) {
      state.transfers = ev.data;
      if (state.tab === 'server-storage') renderMain();
    } else {
      refreshServerDashboard();
    }
  });

  onHostEvent('remote-frame', (payload) => {
    if (!state.viewerOpen || !payload || payload.serverId !== state.selectedServerId) return;
    const frame = payload.frame;
    if (!frame) return;
    if (frame.kind === 'connected') {
      resetViewerConnection();
      state.viewerConnected = true;
      state.viewerSessionId = frame.sessionId;
      state.viewerTrusted = frame.trusted;
      state.viewerClipboard = frame.clipboardEnabled;
      state.viewerViewOnly = frame.viewOnly;
      renderSidebar();
      if (state.tab === 'client-viewer') renderMain();
      loadViewerFiles().catch(() => {});
      return;
    }
    if (frame.kind === 'closed') {
      clearRemoteViewer();
      return;
    }
    if (['restarting', 'reconnecting', 'disconnected'].includes(frame.kind)) {
      if (state.viewerConnected || frame.kind !== 'disconnected') {
        resetViewerConnection();
        state.viewerStatus = frame.kind === 'restarting' ? 'viewerRestarting' : 'viewerReconnecting';
        if (state.tab === 'client-viewer') renderMain();
      }
      return;
    }
    if (['denied', 'error', 'unavailable', 'restart-timeout', 'stopped'].includes(frame.kind)) {
      const message = { denied: 'viewerDenied', 'restart-timeout': 'restartTimeout', stopped: 'historyStopped' };
      toast(t(message[frame.kind] || 'viewerActionFailed'), frame.kind !== 'stopped');
      return;
    }
    if (frame.sessionId !== state.viewerSessionId) return;
    switch (frame.kind) {
      case 'policy':
        state.viewerViewOnly = frame.viewOnly;
        state.viewerOwnerViewOnly = frame.ownerViewOnly;
        state.viewerClipboard = frame.clipboardEnabled;
        state.viewerMods = 0;
        if (state.tab === 'client-viewer') renderMain();
        break;
      case 'locked':
        if (state.viewerLocked) break;
        state.viewerLocked = true;
        viewerImage = latestJpeg = null;
        if (state.tab === 'client-viewer') renderMain();
        break;
      case 'meta':
        if (frame.width && frame.height) {
          state.viewerWidth = frame.width;
          state.viewerHeight = frame.height;
          state.viewerCursorX = Math.max(0, Math.min(1, frame.cursorX / frame.width));
          state.viewerCursorY = Math.max(0, Math.min(1, frame.cursorY / frame.height));
          paintViewerFrame();
        }
        break;
      case 'control': {
        const control = frame.control;
        if (control.type === 'monitor-changed') {
          state.viewerMonitor = control.monitor;
          state.viewerWidth = control.width;
          state.viewerHeight = control.height;
          viewerImage = latestJpeg = null;
          const canvas = byId('remoteCanvas');
          if (canvas) canvas.getContext('2d').clearRect(0, 0, canvas.width, canvas.height);
          if (byId('viewerMonitor')) byId('viewerMonitor').value = String(control.monitor);
          paintViewerFrame();
        }
        if (control.type === 'privacy-state') {
          state.viewerPrivacy = control.active;
          state.viewerPrivacyUnsupported = !control.supported;
          if (!control.supported) toast(t('privacyUnavailable'), true);
          if (state.tab === 'client-viewer') renderMain();
        }
        if (control.type === 'chat') addViewerChat(control.text, false);
        break;
      }
      case 'frame':
        if (state.viewerLocked) {
          state.viewerLocked = false;
          if (state.tab === 'client-viewer') renderMain();
        }
        state.viewerFps = frame.fps;
        state.viewerBitrate = frame.bitsPerSecond;
        updateViewerStats();
        queueViewerFrame(frame);
        break;
      case 'ping':
        state.viewerRtt = frame.rttMs;
        updateViewerStats();
        adaptViewerQuality();
        break;
    }
  });

  onHostEvent('viewer-transfer', (job) => {
    if (!job?.progress) return;
    state.viewerTransfers.set(job.progress.id, job);
    if (state.viewerTransfers.size > 128) {
      const completed = [...state.viewerTransfers].find(([, value]) => ['completed', 'failed'].includes(value.progress.status));
      if (completed) state.viewerTransfers.delete(completed[0]);
    }
    updateViewerTransfers();
  });

  onHostEvent('viewer-notice', (notice) => {
    if (state.tab !== 'client-viewer' || !state.viewerOpen) return;
    if (notice.code === 'audioUnavailable') {
      state.viewerAudio = false;
      renderMain();
    }
    toast(t(notice.code), true);
  });

  window.addEventListener('resize', paintViewerFrame);

  onHostEvent('client-transfer', (prog) => {
    if (!prog) return;
    const idx = state.clientTransfers.findIndex((x) => x.id === prog.id);
    if (idx >= 0) state.clientTransfers[idx] = prog;
    else state.clientTransfers.unshift(prog);
    if (state.tab === 'client-files') renderMain();
  });

  // ---- Timers for Pairing & Approval Countdowns ----
  setInterval(() => {
    if (state.pairStatus?.active) {
      const rem = Math.max(0, Math.ceil((state.pairStatus.expiresAt - Date.now()) / 1000));
      const el = document.getElementById('pairCountdownPill');
      if (el) el.textContent = `${Math.floor(rem / 60)}:${String(rem % 60).padStart(2, '0')} · ${state.pairStatus.remaining}/5`;
      if (rem === 0) refreshServerDashboard();
    }
    if (state.activeApproval) {
      const rem = Math.max(0, Math.ceil((state.activeApproval.expiresAt - Date.now()) / 1000));
      const el = document.getElementById('approvalCountdown');
      const bar = document.getElementById('approvalProgress');
      if (el) el.textContent = `${rem}s`;
      if (bar) bar.style.width = `${Math.min(100, Math.round((rem / 30) * 100))}%`;
    }
  }, 1000);

  // ---- Wire Global Chrome Buttons ----
  document.getElementById('roleServerBtn').onclick = () => {
    state.role = 'server';
    rpc('app.savePreferences', { role: 'server' }).catch(() => {});
    switchTab('server-dashboard');
  };
  document.getElementById('roleClientBtn').onclick = () => {
    state.role = 'client';
    rpc('app.savePreferences', { role: 'client' }).catch(() => {});
    switchTab('client-addressbook');
  };
  document.getElementById('themeSelect').onchange = (event) => {
    state.theme = event.target.value;
    rpc('app.savePreferences', { theme: state.theme }).catch(() => {});
    applyThemeAndLang();
  };
  document.getElementById('supportBtn').onclick = () => {
    rpc('app.openSupport').catch(() => toast(t('supportOpenFailed'), true));
  };
  document.getElementById('langBtn').onclick = () => {
    state.lang = state.lang === 'ar' ? 'en' : 'ar';
    rpc('app.savePreferences', { language: state.lang }).catch(() => {});
    applyThemeAndLang();
    renderMain();
  };
  document.getElementById('activeSessionChip').onclick = () => switchTab('server-dashboard');
  document.getElementById('btnApproveReject').onclick = () => decideActiveApproval('reject', false);
  document.getElementById('btnApproveOnce').onclick = () => decideActiveApproval('approve', false);
  document.getElementById('btnApproveTrust').onclick = () => decideActiveApproval('approve', true);

  document.getElementById('pairModalClose').onclick = () => document.getElementById('pairModal').classList.add('hidden');
  document.getElementById('pairCancelBtn').onclick = () => document.getElementById('pairModal').classList.add('hidden');
  document.getElementById('pairSubmitBtn').onclick = async () => {
    try {
      const code = document.getElementById('pairCodeInput').value;
      const deviceName = document.getElementById('pairDeviceNameInput').value;
      const res = await rpc('client.pair', { serverId: state.pairModalServerId, code, deviceName });
      state.servers = await rpc('client.listServers');
      const box = document.getElementById('pairResultBox');
      box.className = 'row-item';
      box.innerHTML = `<div><div class="row-title">✓ Paired (${res.trusted ? t('trusted') : t('untrusted')})</div><div class="row-sub ltr">${esc(t('pairingCompare'))}: ${esc(res.compareFingerprint)}</div></div>`;
      renderSidebar();
      renderMain();
      toast('Paired successfully');
    } catch (e) { toast(e.message, true); }
  };
  document.getElementById('qrModalClose').onclick = () => document.getElementById('qrModal').classList.add('hidden');

  // ---- Bootstrap ----
  (async function bootstrap() {
    try {
      const init = await rpc('app.init');
      document.getElementById('sbVersion').textContent = init.version ? 'v' + init.version : '';
      state.machineName = init.machineName || '';
      state.shortDeviceFp = init.shortDeviceFingerprint || '';
      state.keyExportable = Boolean(init.keyExportable);
      state.role = init.role || 'server';
      state.theme = init.theme || 'dark';
      state.lang = init.language || 'ar';
      state.startup = init.startup || null;
      state.servers = init.servers || [];
      state.tab = init.initialTab || (state.role === 'client' ? 'client-addressbook' : 'server-dashboard');
    } catch (e) {
      toast(e.message, true);
    }
    applyThemeAndLang();
    await switchTab(state.tab);
  })();
})();
