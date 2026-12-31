const SESSION_KEY = "tg2bw_session_v1";

const ROLE_CONFIG = {
  UTENTE: {
    subtitle: "Area Utente — Conferimento smartphone & verifica esito finale",
    badgeClass: "badge-cyan",
    tabs: [
      { id: "my-devices", label: "I miei Dispositivi & Esiti" },
      { id: "conferisci", label: "Conferisci Smartphone (Fase 1)" },
    ],
  },
  OPERATORE: {
    subtitle: "Area Operatore — Ricezione, Data Wiping NIST SP 800-88, CV YOLOv8 & Routing",
    badgeClass: "badge-green",
    tabs: [
      { id: "operatore", label: "Processo Operativo (Fasi 2–3)" },
      { id: "explorer", label: "Archivi Tecnici (PG / IPFS / Solana)" },
    ],
  },
  RICONDIZIONATORE_LOOP_A: {
    subtitle: "Area Ricondizionatore — Laboratorio Loop A (Classi A–C · Riuso)",
    badgeClass: "badge-cyan",
    tabs: [
      { id: "loop-a", label: "Laboratorio Ricondizionamento (Loop A)" },
    ],
  },
  RICICLATORE_LOOP_B: {
    subtitle: "Area Riciclatore — Impianto Loop B (Classi D–E · Recupero Materie Prime)",
    badgeClass: "badge-amber",
    tabs: [
      { id: "loop-b", label: "Impianto Recupero Materie Prime (Loop B)" },
    ],
  },
  AMMINISTRATORE: {
    subtitle: "Area Amministratore — Supervisione globale, RBAC on-chain & Audit",
    badgeClass: "badge-green",
    tabs: [
      { id: "admin-overview", label: "Panoramica & Audit" },
      { id: "admin-users", label: "Utenti & Ruoli RBAC" },
      { id: "explorer", label: "Explorer Solana / IPFS / PG" },
    ],
  },
};

const LOOP_A_COMPONENTS = ["SCHERMO", "BATTERIA", "SUB_BOARD", "FLEX", "PORTA_USB"];
const LOOP_B_MATERIALS = [
  "Oro (Au)",
  "Rame (Cu)",
  "Cobalto (Co)",
  "Litio (Li)",
  "Terre Rare (Nd/Dy)",
  "Alluminio/Plastica",
];

const CV_COMPONENTS = [
  { key: "SCHERMO", label: "1. Schermo", hint: "peso 30%", keywords: ["schermo", "screen", "display"] },
  { key: "BATTERIA", label: "2. Batteria", hint: "peso 30%", keywords: ["batteria", "battery", "batt"] },
  { key: "SCHEDA_MADRE", label: "3. Scheda Madre", hint: "critica ≥ 0,80", keywords: ["scheda_madre", "schedamadre", "scheda-madre", "motherboard", "mainboard", "mobo", "pcb"] },
  { key: "SUB_BOARD", label: "4. Sub-Board", hint: "peso 15%", keywords: ["sub_board", "subboard", "sub-board", "daughterboard"] },
  { key: "FLEX", label: "5. Flex", hint: "peso 15%", keywords: ["flex", "flat", "cavo", "cable"] },
  { key: "PORTA_USB", label: "6. Porta USB", hint: "peso 10%", keywords: ["porta_usb", "portausb", "porta-usb", "usb", "ricarica", "charging", "typec", "type-c"] },
];

const MAX_CV_FILE_BYTES = 15 * 1024 * 1024;
const DIRECT_DATAURL_MAX_BYTES = 2 * 1024 * 1024;
const MAX_CV_DIM = 1280;

let state = {
  token: null,
  user: null,
  devices: [],
  presets: [],
  activeTab: null,
  cvMode: "UPLOAD",
  cvUploads: {},
};

const $ = (id) => document.getElementById(id);

function esc(s) {
  return String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}

function fmtBool(v) { return v ? "Sì" : "No"; }
function fmtNumIt(v, dec = 2) {
  if (v === null || v === undefined) return "n/a";
  return Number(v).toFixed(dec).replace(".", ",");
}

function fmtStateBadge(stato) {
  if (stato === "COMPLETATO") return `<span class="badge badge-green">${stato}</span>`;
  if (stato.includes("LOOP_A")) return `<span class="badge badge-cyan">${stato}</span>`;
  if (stato.includes("LOOP_B")) return `<span class="badge badge-amber">${stato}</span>`;
  if (stato === "SANITIZZATO") return `<span class="badge badge-green">${stato}</span>`;
  return `<span class="badge badge-cyan">${stato}</span>`;
}

function showToast(msg, isError = false) {
  const el = $("toast");
  el.textContent = msg;
  el.className = isError ? "toast error" : "toast";
  el.classList.remove("hidden");
  clearTimeout(window._toastTimer);
  window._toastTimer = setTimeout(() => el.classList.add("hidden"), 4500);
}

async function api(url, opts = {}) {
  const headers = Object.assign({ "Content-Type": "application/json" }, opts.headers || {});
  if (state.token) headers["Authorization"] = `Bearer ${state.token}`;
  const res = await fetch(url, Object.assign({}, opts, { headers }));
  const data = await res.json().catch(() => ({}));
  if (res.status === 401 && !url.includes("/api/auth/login")) {
    clearSession();
    showAuthScreen("Sessione scaduta. Effettua nuovamente l'accesso.");
    throw new Error(data.error || "Sessione scaduta");
  }
  if (!res.ok) throw new Error(data.error || `HTTP ${res.status}`);
  return data;
}

function saveSession(token, user) {
  state.token = token;
  state.user = user;
  sessionStorage.setItem(SESSION_KEY, JSON.stringify({ token, user }));
}

function clearSession() {
  state.token = null;
  state.user = null;
  state.devices = [];
  state.presets = [];
  state.activeTab = null;
  sessionStorage.removeItem(SESSION_KEY);
}

function showAuthScreen(errMsg = "") {
  $("authScreen").classList.remove("hidden");
  $("appShell").classList.add("hidden");
  const err = $("authError");
  if (errMsg) {
    err.textContent = errMsg;
    err.classList.remove("hidden");
  } else {
    err.classList.add("hidden");
  }
}

async function enterApp() {
  const cfg = ROLE_CONFIG[state.user.ruolo];
  if (!cfg) {
    showAuthScreen("Ruolo non riconosciuto: " + state.user.ruolo);
    return;
  }
  $("authScreen").classList.add("hidden");
  $("appShell").classList.remove("hidden");

  $("activeUsername").textContent = state.user.username;
  $("activePubkey").textContent = state.user.publicKeySolana.slice(0, 14) + "…";
  const badge = $("roleBadge");
  badge.textContent = state.user.ruolo;
  badge.className = `badge ${cfg.badgeClass}`;
  $("roleSubtitle").textContent = cfg.subtitle;

  // Costruisce solo le tab autorizzate per il ruolo corrente
  const nav = $("navTabs");
  nav.innerHTML = cfg.tabs.map((t, i) => `<button class="tab ${i === 0 ? "active" : ""}" data-tab="${t.id}">${esc(t.label)}</button>`).join("");
  nav.querySelectorAll(".tab").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  });

  document.querySelectorAll(".tab-panel").forEach((p) => p.classList.remove("active"));
  state.activeTab = cfg.tabs[0].id;
  $(`tab-${state.activeTab}`).classList.add("active");

  await refreshWorkspace();
}

async function switchTab(tabId) {
  state.activeTab = tabId;
  document.querySelectorAll("#navTabs .tab").forEach((b) => b.classList.toggle("active", b.dataset.tab === tabId));
  document.querySelectorAll(".tab-panel").forEach((p) => p.classList.toggle("active", p.id === `tab-${tabId}`));
  if (tabId === "explorer") await loadExplorers();
  if (tabId === "admin-users") await loadAdminUsers();
}

async function refreshWorkspace() {
  if (!state.user) return;
  const role = state.user.ruolo;
  state.devices = await api("/api/devices");

  renderKpis(role, state.devices);

  if (role === "UTENTE") {
    const [notifs, presets] = await Promise.all([api("/api/notifications"), api("/api/dpp/presets")]);
    state.presets = presets;
    renderPresets();
    renderUserDevices(state.devices);
    renderNotifications("userNotifications", notifs);
    renderShipSelect(state.devices);
  } else if (role === "OPERATORE") {
    renderOperatorSelect(state.devices);
    renderCvUploadGrid();
    setCvMode(state.cvMode);
    if (state.activeTab === "explorer") await loadExplorers();
  } else if (role === "RICONDIZIONATORE_LOOP_A") {
    renderLoopA(state.devices);
  } else if (role === "RICICLATORE_LOOP_B") {
    renderLoopB(state.devices);
  } else if (role === "AMMINISTRATORE") {
    const notifs = await api("/api/notifications");
    renderAdminDevices(state.devices);
    renderNotifications("adminNotifications", notifs);
    if (state.activeTab === "admin-users") await loadAdminUsers();
    if (state.activeTab === "explorer") await loadExplorers();
  }
}

function renderKpis(role, devices) {
  const kpi = $("kpiStrip");
  if (role === "UTENTE") {
    const done = devices.filter((d) => d.stato === "COMPLETATO").length;
    const inTransit = devices.filter((d) => d.stato !== "COMPLETATO").length;
    kpi.innerHTML = `
      <div class="kpi-card"><div class="kpi-label">I miei dispositivi</div><div class="kpi-value">${devices.length}</div></div>
      <div class="kpi-card"><div class="kpi-label">In lavorazione / spedizione</div><div class="kpi-value cyan">${inTransit}</div></div>
      <div class="kpi-card"><div class="kpi-label">Esiti finali disponibili</div><div class="kpi-value green">${done}</div></div>
      <div class="kpi-card"><div class="kpi-label">Certificati verificabili</div><div class="kpi-value amber">${devices.filter((d) => d.certificatoSanitizzazione?.cidIPFSCertificato).length}</div></div>
    `;
  } else if (role === "RICONDIZIONATORE_LOOP_A") {
    const queue = devices.filter((d) => d.stato === "INSTRADATO_LOOP_A").length;
    const done = devices.filter((d) => d.stato === "COMPLETATO").length;
    kpi.innerHTML = `
      <div class="kpi-card"><div class="kpi-label">Coda Loop A da lavorare</div><div class="kpi-value cyan">${queue}</div></div>
      <div class="kpi-card"><div class="kpi-label">Ricondizionati completati</div><div class="kpi-value green">${done}</div></div>
      <div class="kpi-card"><div class="kpi-label">Totale Loop A assegnati</div><div class="kpi-value">${devices.length}</div></div>
      <div class="kpi-card"><div class="kpi-label">Classi gestite</div><div class="kpi-value amber">A · B · C</div></div>
    `;
  } else if (role === "RICICLATORE_LOOP_B") {
    const queue = devices.filter((d) => d.stato === "INSTRADATO_LOOP_B").length;
    const done = devices.filter((d) => d.stato === "COMPLETATO").length;
    kpi.innerHTML = `
      <div class="kpi-card"><div class="kpi-label">Coda Loop B da riciclare</div><div class="kpi-value amber">${queue}</div></div>
      <div class="kpi-card"><div class="kpi-label">Recuperi completati</div><div class="kpi-value green">${done}</div></div>
      <div class="kpi-card"><div class="kpi-label">Totale Loop B assegnati</div><div class="kpi-value">${devices.length}</div></div>
      <div class="kpi-card"><div class="kpi-label">Classi gestite</div><div class="kpi-value red">D · E</div></div>
    `;
  } else {
    const loopA = devices.filter((d) => d.indiceRiparabilita?.percorso === "LOOP_A_RICONDIZIONAMENTO").length;
    const loopB = devices.filter((d) => d.indiceRiparabilita?.percorso === "LOOP_B_RICICLO_MATERIE_PRIME").length;
    const done = devices.filter((d) => d.stato === "COMPLETATO").length;
    kpi.innerHTML = `
      <div class="kpi-card"><div class="kpi-label">Dispositivi visibili</div><div class="kpi-value">${devices.length}</div></div>
      <div class="kpi-card"><div class="kpi-label">Instradati Loop A</div><div class="kpi-value cyan">${loopA}</div></div>
      <div class="kpi-card"><div class="kpi-label">Instradati Loop B</div><div class="kpi-value amber">${loopB}</div></div>
      <div class="kpi-card"><div class="kpi-label">Cicli completati</div><div class="kpi-value green">${done}</div></div>
    `;
  }
}

// ---- UTENTE ----
function renderUserDevices(devices) {
  const wrap = $("myDevicesList");
  if (!devices.length) {
    wrap.innerHTML = `<div class="card muted">Non hai ancora conferito nessuno smartphone. Apri "Conferisci Smartphone (Fase 1)".</div>`;
    return;
  }
  wrap.innerHTML = devices.map((d) => {
    const idx = d.indiceRiparabilita;
    const cert = d.certificatoSanitizzazione;
    const dpp = d.dpp;
    const canVerify = cert && cert.cidIPFSCertificato;
    return `
      <article class="device-card">
        <div class="device-head">
          <div>
            <h3 class="device-title">${esc(d.modello)}</h3>
            <div class="mono">Codice pacco UUID: ${esc(d.codiceUnivoco)}</div>
          </div>
          ${fmtStateBadge(d.stato)}
        </div>
        <div class="meta-grid">
          <div class="meta-box"><span class="meta-k">DPP UE 2023/1669</span><span class="meta-v">${dpp ? `EPREL ${esc(dpp.numeroRegistrazioneEPREL || "n/d")} · Cl. ${esc(dpp.classeRiparabilitaUE || "—")} (${fmtNumIt(dpp.indiceUE)})` : "—"}</span></div>
          <div class="meta-box"><span class="meta-k">Esito / Indice R</span><span class="meta-v">${idx ? `${fmtNumIt(idx.valoreR)} (${esc(idx.classeAssegnata)})` : "In elaborazione"}</span></div>
          <div class="meta-box"><span class="meta-k">Destinazione</span><span class="meta-v">${idx ? (idx.percorso.includes("LOOP_A") ? "Loop A — Ricondizionato" : "Loop B — Riciclo materie") : "In attesa"}</span></div>
          <div class="meta-box"><span class="meta-k">Cancellazione Dati NIST</span><span class="meta-v">${cert?.distruzioneFisica ? "Distruzione fisica (NIST Destroy)" : cert?.wipingSuperato ? `Certificata (${cert.durataMinuti} min)` : cert?.guastiHardware ? "Guasto HW — in attesa distruzione fisica" : "In attesa"}</span></div>
        </div>
        ${d.spedizione?.numeroTracking ? `<div class="muted">Spedizione: <strong>${esc(d.spedizione.corriere)}</strong> · ${esc(d.spedizione.numeroTracking)}</div>` : ""}
        ${d.noteEsito ? `<div class="muted"><strong>Esito finale:</strong> ${esc(d.noteEsito)}</div>` : ""}
        <div class="actions">
          ${dpp ? `<button class="btn btn-sm btn-secondary" onclick="openDppModal('${d.codiceUnivoco}')">Scheda UE 2023/1669</button>` : ""}
          ${canVerify ? `<button class="btn btn-sm btn-primary" onclick="verifyCert('${d.codiceUnivoco}')">Verifica Integrità Certificato (CU-20)</button>` : ""}
        </div>
        <div id="verify-${d.codiceUnivoco}"></div>
      </article>
    `;
  }).join("");
}

function renderShipSelect(devices) {
  const onlyReg = devices.filter((d) => d.stato === "REGISTRATO");
  $("shipDeviceId").innerHTML = onlyReg.length
    ? onlyReg.map((d) => `<option value="${d.codiceUnivoco}">${esc(d.modello)} (${d.codiceUnivoco.slice(0, 8)}…)</option>`).join("")
    : `<option value="">Nessun dispositivo in attesa di spedizione</option>`;
}

// ---- OPERATORE ----
function renderOperatorSelect(devices) {
  const sel = $("opDeviceId");
  const prev = sel.value;
  sel.innerHTML = devices.map((d) => `<option value="${d.codiceUnivoco}">${esc(d.modello)} [${esc(d.stato)}]</option>`).join("");
  if (devices.some((d) => d.codiceUnivoco === prev)) sel.value = prev;
  updateOpStatus();
}

function updateOpStatus() {
  const id = $("opDeviceId").value;
  const d = state.devices.find((x) => x.codiceUnivoco === id);
  $("opDeviceStatus").innerHTML = d
    ? `Stato attuale: ${fmtStateBadge(d.stato)} · EPREL: <strong>${esc(d.dpp?.numeroRegistrazioneEPREL || "n/d")}</strong> · PDA: <span class="mono">${esc(d.pdaSolana)}</span>`
    : "Nessun dispositivo in coda.";
  const hwBox = $("hwFaultBox");
  if (hwBox) {
    const showHwFault = !!(d && d.stato === "IN_VERIFICA"
      && d.certificatoSanitizzazione?.guastiHardware
      && !d.certificatoSanitizzazione?.wipingSuperato);
    hwBox.classList.toggle("hidden", !showHwFault);
  }
}

function formatBytes(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function isSupportedImageFile(file) {
  if (file.type && file.type.startsWith("image/")) return true;
  return /\.(png|jpe?g|webp|gif|bmp)$/i.test(file.name || "");
}

function readFileAsDataUrl(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result));
    reader.onerror = () => reject(new Error(`Errore lettura file "${file.name}".`));
    reader.readAsDataURL(file);
  });
}

async function prepareImageFile(file) {
  if (!file || !isSupportedImageFile(file)) {
    throw new Error(`Formato non supportato per "${file?.name || "file"}". Usa PNG, JPEG, WebP, GIF o BMP.`);
  }
  if (file.size > MAX_CV_FILE_BYTES) {
    throw new Error(`File "${file.name}" troppo grande (max 15 MB).`);
  }

  const objectUrl = URL.createObjectURL(file);
  let width = 0;
  let height = 0;
  let img;
  try {
    img = await new Promise((resolve, reject) => {
      const el = new Image();
      el.onload = () => resolve(el);
      el.onerror = () => reject(new Error(`Impossibile decodificare l'immagine "${file.name}".`));
      el.src = objectUrl;
    });
    width = img.naturalWidth;
    height = img.naturalHeight;
    if (width < 32 || height < 32) {
      throw new Error(`Immagine "${file.name}" troppo piccola (${width}×${height} px). Minimo richiesto: 32×32 px (CU-12 2a).`);
    }

    const isDirectMime = file.type === "image/png" || file.type === "image/jpeg";
    if (isDirectMime && Math.max(width, height) <= MAX_CV_DIM && file.size <= DIRECT_DATAURL_MAX_BYTES) {
      const dataUrl = await readFileAsDataUrl(file);
      return { dataUrl, name: file.name, width, height, sizeBytes: file.size };
    }

    let targetW = width;
    let targetH = height;
    const maxSide = Math.max(width, height);
    if (maxSide > MAX_CV_DIM) {
      const scale = MAX_CV_DIM / maxSide;
      targetW = Math.max(32, Math.round(width * scale));
      targetH = Math.max(32, Math.round(height * scale));
    }
    const canvas = document.createElement("canvas");
    canvas.width = targetW;
    canvas.height = targetH;
    const ctx = canvas.getContext("2d");
    ctx.drawImage(img, 0, 0, targetW, targetH);

    const exportMime = (file.type !== "image/jpeg" && targetW * targetH <= 640 * 480) ? "image/png" : "image/jpeg";
    const dataUrl = exportMime === "image/png"
      ? canvas.toDataURL("image/png")
      : canvas.toDataURL("image/jpeg", 0.90);
    const approxBytes = Math.round(((dataUrl.length - dataUrl.indexOf(",") - 1) * 3) / 4);
    return { dataUrl, name: file.name, width: targetW, height: targetH, sizeBytes: approxBytes };
  } finally {
    URL.revokeObjectURL(objectUrl);
  }
}

function setCvMode(mode) {
  state.cvMode = mode === "PRESET" ? "PRESET" : "UPLOAD";
  const isUpload = state.cvMode === "UPLOAD";
  const btnUp = $("btnCvModeUpload");
  const btnPr = $("btnCvModePreset");
  const pUp = $("cvUploadPanel");
  const pPr = $("cvPresetPanel");
  if (btnUp) btnUp.classList.toggle("active", isUpload);
  if (btnPr) btnPr.classList.toggle("active", !isUpload);
  if (pUp) pUp.classList.toggle("hidden", !isUpload);
  if (pPr) pPr.classList.toggle("hidden", isUpload);
}

function renderCvUploadGrid() {
  const grid = $("cvUploadGrid");
  const counter = $("cvUploadCounter");
  if (!grid || !counter) return;

  const count = CV_COMPONENTS.filter((c) => Boolean(state.cvUploads[c.key])).length;
  counter.textContent = `${count} / 6 immagini caricate`;
  counter.className = count === 6 ? "badge badge-green" : "badge badge-amber";

  grid.innerHTML = CV_COMPONENTS.map((comp) => {
    const item = state.cvUploads[comp.key];
    return `
      <div class="cv-slot ${item ? "has-file" : ""}" data-comp="${comp.key}">
        <div class="cv-slot-head">
          <div>
            <strong>${esc(comp.label)}</strong>
            <div class="cv-slot-hint">${esc(comp.hint)}</div>
          </div>
          ${item ? `<button type="button" class="cv-slot-remove" data-remove="${comp.key}" title="Rimuovi immagine">×</button>` : ""}
        </div>
        <div class="cv-slot-preview" data-pick="${comp.key}">
          ${item
            ? `<img src="${item.dataUrl}" alt="${esc(comp.label)}" />`
            : `<span>Clicca o trascina foto</span>`}
        </div>
        <input type="file" accept="image/*" class="hidden" id="cvFile-${comp.key}" />
        <div class="cv-slot-meta" title="${item ? esc(item.name) : ""}">
          ${item ? `${esc(item.name)} · ${item.width}×${item.height} · ${formatBytes(item.sizeBytes)}` : "Nessun file selezionato"}
        </div>
      </div>
    `;
  }).join("");

  CV_COMPONENTS.forEach((comp) => {
    const slot = grid.querySelector(`.cv-slot[data-comp="${comp.key}"]`);
    const preview = grid.querySelector(`.cv-slot-preview[data-pick="${comp.key}"]`);
    const fileInput = $(`cvFile-${comp.key}`);
    const removeBtn = grid.querySelector(`.cv-slot-remove[data-remove="${comp.key}"]`);

    if (preview && fileInput) {
      preview.addEventListener("click", () => fileInput.click());
      fileInput.addEventListener("change", async () => {
        const file = fileInput.files && fileInput.files[0];
        fileInput.value = "";
        if (file) await assignFileToComponent(comp.key, file);
      });
    }
    if (removeBtn) {
      removeBtn.addEventListener("click", (ev) => {
        ev.stopPropagation();
        delete state.cvUploads[comp.key];
        renderCvUploadGrid();
      });
    }
    if (slot) {
      slot.addEventListener("dragover", (ev) => {
        ev.preventDefault();
        slot.classList.add("dragover");
      });
      slot.addEventListener("dragleave", () => slot.classList.remove("dragover"));
      slot.addEventListener("drop", async (ev) => {
        ev.preventDefault();
        slot.classList.remove("dragover");
        const file = ev.dataTransfer?.files && ev.dataTransfer.files[0];
        if (file) await assignFileToComponent(comp.key, file);
      });
    }
  });
}

async function assignFileToComponent(compKey, file) {
  try {
    const prepared = await prepareImageFile(file);
    state.cvUploads[compKey] = prepared;
    renderCvUploadGrid();
    showToast(`Caricata immagine per ${compKey} (${prepared.width}×${prepared.height}).`);
  } catch (e) {
    showToast(e.message, true);
  }
}

function matchComponentByFilename(filename) {
  const lower = String(filename || "").toLowerCase();
  for (const comp of CV_COMPONENTS) {
    if (comp.keywords.some((kw) => lower.includes(kw))) {
      return comp.key;
    }
  }
  return null;
}

async function handleBulkFiles(fileList) {
  const files = Array.from(fileList || []).slice(0, 6);
  if (!files.length) return;

  const assigned = new Set();
  const unmatched = [];
  let loadedCount = 0;
  let errorCount = 0;

  for (const file of files) {
    const matched = matchComponentByFilename(file.name);
    if (matched && !assigned.has(matched)) {
      assigned.add(matched);
      try {
        state.cvUploads[matched] = await prepareImageFile(file);
        loadedCount++;
      } catch (e) {
        errorCount++;
        showToast(e.message, true);
      }
    } else {
      unmatched.push(file);
    }
  }

  let fallbackIdx = 0;
  for (const file of unmatched) {
    let targetKey = null;
    for (const comp of CV_COMPONENTS) {
      if (!assigned.has(comp.key) && !state.cvUploads[comp.key]) {
        targetKey = comp.key;
        break;
      }
    }
    if (!targetKey) {
      while (fallbackIdx < CV_COMPONENTS.length && assigned.has(CV_COMPONENTS[fallbackIdx].key)) {
        fallbackIdx++;
      }
      if (fallbackIdx < CV_COMPONENTS.length) {
        targetKey = CV_COMPONENTS[fallbackIdx].key;
        fallbackIdx++;
      }
    }
    if (!targetKey) break;
    assigned.add(targetKey);
    try {
      state.cvUploads[targetKey] = await prepareImageFile(file);
      loadedCount++;
    } catch (e) {
      errorCount++;
      showToast(e.message, true);
    }
  }

  renderCvUploadGrid();
  if (loadedCount > 0) {
    showToast(`Caricate ${loadedCount} immagini${errorCount ? ` (${errorCount} scartate)` : ""}.`);
  }
}

// ---- RICONDIZIONATORE LOOP A ----
function renderLoopA(devices) {
  const wrap = $("loopAList");
  if (!devices.length) {
    wrap.innerHTML = `<div class="card muted">Nessun dispositivo assegnato al Loop A.</div>`;
    return;
  }
  wrap.innerHTML = devices.map((d) => {
    const pending = d.stato === "INSTRADATO_LOOP_A";
    const dets = d.analisiComputerVision?.rilevazioni || [];
    const idx = d.indiceRiparabilita;
    return `
      <div class="work-card ${pending ? "pending-a" : "completed"}">
        <div class="device-head">
          <div>
            <h3 class="device-title">${esc(d.modello)} — ${idx ? `${esc(idx.classeAssegnata)} (R = ${fmtNumIt(idx.valoreR)})` : ""}</h3>
            <div class="mono">UUID: ${esc(d.codiceUnivoco)} · PDA: ${esc(d.pdaSolana)}</div>
          </div>
          ${fmtStateBadge(d.stato)}
        </div>
        <div class="muted" style="margin:6px 0">
          Difetti dichiarati dall'utente: <strong>${esc((d.questionario?.difettiDichiarati || []).join(", ") || "Nessuno")}</strong>
          ${d.dpp?.linkDisponibilitaPezziRicambio ? ` · <span class="dpp-link">Ricambi UE: ${esc(d.dpp.linkDisponibilitaPezziRicambio)}</span>` : ""}
        </div>
        ${dets.length ? `
          <div class="img-grid" style="margin-bottom:12px">
            ${dets.map((det) => `
              <div class="img-card">
                <img src="/api/devices/${d.codiceUnivoco}/image/${det.componente}?token=${encodeURIComponent(state.token)}" alt="${esc(det.componente)}" />
                <div class="cap"><strong>${esc(det.componente)}</strong><br/>${esc(det.tipoDifetto)} · g=${fmtNumIt(det.gravita)}</div>
              </div>`).join("")}
          </div>` : ""}
        <div class="actions" style="margin-bottom:10px">
          ${d.dpp ? `<button class="btn btn-sm btn-secondary" onclick="openDppModal('${d.codiceUnivoco}')">Apri Scheda UE 2023/1669</button>` : ""}
        </div>
        ${pending ? `
          <hr />
          <div class="form-row">
            <label>Componenti sostituite durante il ricondizionamento</label>
            <div class="check-grid">
              ${LOOP_A_COMPONENTS.map((c) => `<label class="check-chip"><input type="checkbox" class="compA-${d.codiceUnivoco}" value="${c}" ${c === "BATTERIA" ? "checked" : ""} /> ${c}</label>`).join("")}
            </div>
          </div>
          <div class="form-row">
            <label>Note tecniche &amp; collaudo QC</label>
            <input id="noteA-${d.codiceUnivoco}" type="text" placeholder="es. Sostituita batteria con ricambio originale; test accensione e carica OK." />
          </div>
          <div class="actions">
            <button class="btn btn-primary" onclick="submitLoopA('${d.codiceUnivoco}', true)">Registra Ricondizionamento Completato (On-Chain)</button>
            <button class="btn btn-danger" onclick="submitLoopA('${d.codiceUnivoco}', false)">Segnala Esito Negativo ad Admin (CU-17 3a)</button>
          </div>
        ` : `<div class="verify-box verify-ok"><strong>Completato:</strong> ${esc(d.noteEsito || "")}</div>`}
      </div>
    `;
  }).join("");
}

async function submitLoopA(id, esitoPositivo) {
  try {
    const componentiSostituiti = Array.from(document.querySelectorAll(`.compA-${id}:checked`)).map((el) => el.value);
    const note = $(`noteA-${id}`).value.trim() || (esitoPositivo ? "Collaudo QC superato." : "Impossibile ripristinare il dispositivo.");
    await api(`/api/devices/${id}/completa-loop`, {
      method: "POST",
      body: JSON.stringify({ esitoPositivo, componentiSostituiti, note }),
    });
    showToast(esitoPositivo ? "Ricondizionamento Loop A registrato su Solana!" : "Esito negativo segnalato all'Amministratore.");
    await refreshWorkspace();
  } catch (e) {
    showToast(e.message, true);
  }
}

// ---- RICICLATORE LOOP B ----
function renderLoopB(devices) {
  const wrap = $("loopBList");
  if (!devices.length) {
    wrap.innerHTML = `<div class="card muted">Nessun dispositivo assegnato al Loop B.</div>`;
    return;
  }
  wrap.innerHTML = devices.map((d) => {
    const pending = d.stato === "INSTRADATO_LOOP_B";
    const dets = d.analisiComputerVision?.rilevazioni || [];
    const idx = d.indiceRiparabilita;
    return `
      <div class="work-card ${pending ? "pending-b" : "completed"}">
        <div class="device-head">
          <div>
            <h3 class="device-title">${esc(d.modello)} — ${idx ? `${esc(idx.classeAssegnata)} (R = ${fmtNumIt(idx.valoreR)})` : ""}</h3>
            <div class="mono">UUID: ${esc(d.codiceUnivoco)} · PDA: ${esc(d.pdaSolana)}</div>
          </div>
          ${fmtStateBadge(d.stato)}
        </div>
        ${idx?.regolaCriticaSchedaMadreAttivata && !d.certificatoSanitizzazione?.guastiHardware ? `<div class="verify-box verify-fail" style="margin:8px 0"><strong>Regola critica Scheda Madre:</strong> gravità ≥ 0,80 → avviato direttamente al recupero materie prime critiche.</div>` : ""}
        ${d.certificatoSanitizzazione?.guastiHardware ? `<div class="verify-box verify-fail" style="margin:8px 0"><strong>Guasto hardware da Fase 2 (CU-09 2a):</strong> dispositivo instradato direttamente a Loop B senza analisi CV. Al completamento del recupero verrà emesso automaticamente il certificato di distruzione fisica <strong>NIST SP 800-88 Destroy</strong> notarizzato su IPFS e Solana.</div>` : ""}
        <div class="muted" style="margin:6px 0">
          Batteria DPP: <strong>${d.dpp?.capacitaNominaleBatteriaMah ?? "n/d"} mAh</strong> · Sostituibile utente: <strong>${fmtBool(d.dpp?.batteriaSostituibileUtente)}</strong>
        </div>
        ${dets.length ? `
          <div class="img-grid" style="margin-bottom:12px">
            ${dets.map((det) => `
              <div class="img-card">
                <img src="/api/devices/${d.codiceUnivoco}/image/${det.componente}?token=${encodeURIComponent(state.token)}" alt="${esc(det.componente)}" />
                <div class="cap"><strong>${esc(det.componente)}</strong><br/>${esc(det.tipoDifetto)} · g=${fmtNumIt(det.gravita)}</div>
              </div>`).join("")}
          </div>` : ""}
        <div class="actions" style="margin-bottom:10px">
          ${d.dpp ? `<button class="btn btn-sm btn-secondary" onclick="openDppModal('${d.codiceUnivoco}')">Apri Scheda UE 2023/1669</button>` : ""}
        </div>
        ${pending ? `
          <hr />
          <div class="form-row">
            <label>Materie prime critiche &amp; metalli preziosi recuperati</label>
            <div class="check-grid">
              ${LOOP_B_MATERIALS.map((m, i) => `<label class="check-chip"><input type="checkbox" class="matB-${d.codiceUnivoco}" value="${m}" ${i < 3 ? "checked" : ""} /> ${m}</label>`).join("")}
            </div>
          </div>
          <div class="form-row">
            <label>Note smontaggio e recupero</label>
            <input id="noteB-${d.codiceUnivoco}" type="text" placeholder="es. Estratti 0.03g Au, 12g Cu e batteria Li-Ion avviata a riciclo certificato." />
          </div>
          <div class="actions">
            <button class="btn btn-amber" onclick="submitLoopB('${d.codiceUnivoco}', true)">Registra Recupero Completato (On-Chain)</button>
            <button class="btn btn-danger" onclick="submitLoopB('${d.codiceUnivoco}', false)">Segnala Esito Negativo ad Admin (CU-18 3a)</button>
          </div>
        ` : `<div class="verify-box verify-ok"><strong>Completato:</strong> ${esc(d.noteEsito || "")}</div>`}
      </div>
    `;
  }).join("");
}

async function submitLoopB(id, esitoPositivo) {
  try {
    const materieRecuperate = Array.from(document.querySelectorAll(`.matB-${id}:checked`)).map((el) => el.value);
    const note = $(`noteB-${id}`).value.trim() || (esitoPositivo ? "Materie prime recuperate e smaltimento certificato." : "Anomalia nel recupero materiali.");
    await api(`/api/devices/${id}/completa-loop`, {
      method: "POST",
      body: JSON.stringify({ esitoPositivo, materieRecuperate, note }),
    });
    showToast(esitoPositivo ? "Recupero materie prime Loop B registrato su Solana!" : "Esito negativo segnalato all'Amministratore.");
    await refreshWorkspace();
  } catch (e) {
    showToast(e.message, true);
  }
}

// ---- AMMINISTRATORE ----
function renderAdminDevices(devices) {
  const wrap = $("adminDevicesList");
  wrap.innerHTML = devices.map((d) => {
    const idx = d.indiceRiparabilita;
    const cert = d.certificatoSanitizzazione;
    const canVerify = cert && cert.cidIPFSCertificato;
    return `
      <article class="device-card">
        <div class="device-head">
          <div>
            <h3 class="device-title">${esc(d.modello)}</h3>
            <div class="mono">Owner: ${esc(d.ownerUsername)} · UUID: ${esc(d.codiceUnivoco.slice(0, 12))}…</div>
          </div>
          ${fmtStateBadge(d.stato)}
        </div>
        <div class="meta-grid">
          <div class="meta-box"><span class="meta-k">EPREL / UE 2023/1669</span><span class="meta-v">${esc(d.dpp?.numeroRegistrazioneEPREL || "n/d")} · Cl. ${esc(d.dpp?.classeRiparabilitaUE || "—")}</span></div>
          <div class="meta-box"><span class="meta-k">Indice R</span><span class="meta-v">${idx ? `${fmtNumIt(idx.valoreR)} (${esc(idx.classeAssegnata)})` : "—"}</span></div>
        </div>
        <div class="actions">
          ${d.dpp ? `<button class="btn btn-sm btn-secondary" onclick="openDppModal('${d.codiceUnivoco}')">Scheda UE</button>` : ""}
          ${canVerify ? `<button class="btn btn-sm btn-primary" onclick="verifyCert('${d.codiceUnivoco}')">Verifica Integrità</button>` : ""}
          ${canVerify ? `<button class="btn btn-sm btn-danger" onclick="tamperCert('${d.codiceUnivoco}')">Simula Tamper 1-bit</button>` : ""}
        </div>
        <div id="verify-${d.codiceUnivoco}"></div>
      </article>
    `;
  }).join("");
}

const ALL_ROLES = [
  "UTENTE",
  "OPERATORE",
  "RICONDIZIONATORE_LOOP_A",
  "RICICLATORE_LOOP_B",
  "AMMINISTRATORE",
];

async function loadAdminUsers() {
  const users = await api("/api/auth/users");
  $("usersTableWrap").innerHTML = `
    <table class="table">
      <thead>
        <tr>
          <th>Username</th>
          <th>Email</th>
          <th>Ruolo attuale</th>
          <th>Chiave Pubblica Solana</th>
          <th>Nuovo ruolo</th>
          <th>Azione</th>
        </tr>
      </thead>
      <tbody>${users.map((u, idx) => {
        const isMe = state.user && u.username.toLowerCase() === state.user.username.toLowerCase();
        const opts = ALL_ROLES.map((r) => `<option value="${r}" ${r === u.ruolo ? "selected" : ""}>${r}</option>`).join("");
        return `
        <tr>
          <td><strong>${esc(u.username)}</strong>${isMe ? ` <span class="badge badge-green">tu</span>` : ""}</td>
          <td>${esc(u.email)}</td>
          <td><span class="badge badge-cyan">${esc(u.ruolo)}</span></td>
          <td class="mono">${esc(u.publicKeySolana.slice(0, 16))}…</td>
          <td>
            <select id="roleSel-${idx}" style="padding:5px 8px;font-size:12px">
              ${opts}
            </select>
          </td>
          <td>
            <button class="btn btn-sm btn-primary" data-username="${esc(u.username)}" onclick="updateAccountRole(this.dataset.username, ${idx})">
              Aggiorna ruolo
            </button>
          </td>
        </tr>`;
      }).join("")}
      </tbody>
    </table>
  `;
}

async function updateAccountRole(username, idx) {
  const sel = $(`roleSel-${idx}`);
  if (!sel) return;
  const nuovoRuolo = sel.value;
  try {
    const res = await api("/api/admin/roles", {
      method: "POST",
      body: JSON.stringify({ username, ruolo: nuovoRuolo }),
    });
    const txShort = (res.txSignature || "").slice(0, 14);
    showToast(`Ruolo di ${username} aggiornato a ${nuovoRuolo} (Tx: ${txShort}…)`);
    if (state.user && username.toLowerCase() === state.user.username.toLowerCase()) {
      const me = await api("/api/auth/me");
      saveSession(state.token, me.user);
      await enterApp();
    } else {
      await loadAdminUsers();
    }
  } catch (e) {
    showToast(e.message, true);
  }
}

// ---- CONDIVISI (Verifica CU-20, Notifiche, Explorer, Scheda DPP) ----
async function verifyCert(id) {
  try {
    const v = await api(`/api/devices/${id}/verifica-integrita`);
    const cls = v.integro ? "verify-ok" : "verify-fail";
    const box = $(`verify-${id}`);
    if (box) {
      box.innerHTML = `
        <div class="verify-box ${cls}">
          <strong>${esc(v.badge)}</strong>
          <div class="mono">Locale:   ${esc(v.hashLocaleSHA256)}</div>
          <div class="mono">On-chain: ${esc(v.hashOnChainSHA256)}</div>
          <div class="mono">CID IPFS: ${esc(v.cidIPFS)}</div>
        </div>
      `;
    }
    showToast(v.badge, !v.integro);
  } catch (e) {
    showToast(e.message, true);
  }
}

async function tamperCert(id) {
  try {
    await api(`/api/devices/${id}/demo-tamper`, { method: "POST" });
    showToast("Manomissione di 1 bit simulata su IPFS.", true);
    await verifyCert(id);
  } catch (e) {
    showToast(e.message, true);
  }
}

function renderNotifications(containerId, notifs) {
  const el = $(containerId);
  if (!el) return;
  el.innerHTML = notifs.length
    ? notifs.map((n) => `
      <div class="notif ${esc(n.livello)}">
        <strong>${esc(n.titolo)}</strong> <span class="badge badge-cyan">${esc(n.destinatario)}</span>
        <div class="muted">${esc(n.messaggio)}</div>
      </div>`).join("")
    : `<div class="muted">Nessuna notifica per il tuo account.</div>`;
}

async function loadExplorers() {
  const [solana, ipfs, pg] = await Promise.all([
    api("/api/explorer/solana"),
    api("/api/explorer/ipfs"),
    api("/api/explorer/postgres"),
  ]);
  state.explorer = { solana, ipfs, postgres: pg };
  if (!state.explorerDbFilter) state.explorerDbFilter = "ALL";
  populateIpfsDeviceFilter(ipfs);
  renderExplorerViews();
}

function populateIpfsDeviceFilter(ipfs) {
  const sel = $("ipfsDeviceFilter");
  if (!sel) return;
  const prev = sel.value || "ALL";
  const models = Array.from(new Set((ipfs || []).map((o) => o.dispositivoModello).filter(Boolean))).sort((a, b) => a.localeCompare(b));
  sel.innerHTML = `<option value="ALL">Tutti i telefoni</option>` + models.map((m) => `<option value="${esc(m)}">${esc(m)}</option>`).join("");
  if (prev === "ALL" || models.includes(prev)) sel.value = prev;
}

function ipfsObjectUrl(cid, download = false) {
  const dl = download ? "&download=1" : "";
  return `/api/explorer/ipfs/${encodeURIComponent(cid)}?token=${encodeURIComponent(state.token)}${dl}`;
}

function formatCatBadge(cat) {
  if (cat === "CERTIFICATO") return `<span class="badge badge-green">Certificato Sanitizzazione</span>`;
  if (cat === "IMMAGINE_CV") return `<span class="badge badge-cyan">Immagine CV</span>`;
  if (cat === "BUNDLE_CV") return `<span class="badge badge-amber">Bundle Immagini CV</span>`;
  return `<span class="badge badge-cyan">${esc(cat || "Dati")}</span>`;
}

function matchesQuery(q, ...values) {
  if (!q) return true;
  return values.some((v) => v != null && String(v).toLowerCase().includes(q));
}

function renderExplorerViews() {
  if (!state.explorer) return;
  const { solana, ipfs, postgres } = state.explorer;
  const q = ($("dbSearchInput")?.value || "").trim().toLowerCase();
  const dbFilter = state.explorerDbFilter || "ALL";
  const ipfsCat = $("ipfsCategoryFilter")?.value || "ALL";
  const ipfsDev = $("ipfsDeviceFilter")?.value || "ALL";
  const pgClass = $("pgClassFilter")?.value || "ALL";

  $("cardExplorerIpfs").classList.toggle("hidden", dbFilter !== "ALL" && dbFilter !== "IPFS");
  $("cardExplorerPostgres").classList.toggle("hidden", dbFilter !== "ALL" && dbFilter !== "POSTGRES");
  $("cardExplorerSolana").classList.toggle("hidden", dbFilter !== "ALL" && dbFilter !== "SOLANA");

  // 1) IPFS completo filtrato per categoria, telefono e ricerca globale
  const ipfsRows = (ipfs || []).filter((o) => {
    if (ipfsCat !== "ALL" && o.categoria !== ipfsCat) return false;
    if (ipfsDev !== "ALL" && (o.dispositivoModello || "") !== ipfsDev) return false;
    return matchesQuery(
      q,
      o.cid,
      o.mimeType,
      o.categoria,
      o.categoriaLabel,
      o.dispositivoModello,
      o.dispositivoEprel,
      o.dispositivoStato,
      o.componente,
      o.etichetta,
      o.codiceUnivoco,
      o.sha256Current
    );
  });
  const countCert = ipfsRows.filter((o) => o.categoria === "CERTIFICATO").length;
  const countImg = ipfsRows.filter((o) => o.categoria === "IMMAGINE_CV").length;
  const countBundle = ipfsRows.filter((o) => o.categoria === "BUNDLE_CV").length;

  $("ipfsExplorer").innerHTML = ipfsRows.length ? `
    <div class="muted">Visualizzati <strong>${ipfsRows.length}</strong> su <strong>${ipfs.length}</strong> oggetti — <span class="green"><strong>${countCert}</strong> Certificati</span> · <span class="cyan"><strong>${countImg}</strong> Immagini CV</span> · <span class="amber"><strong>${countBundle}</strong> Bundle CV</span></div>
    <div class="db-scroll">
      <table class="table">
        <thead><tr><th>Anteprima</th><th>Categoria</th><th>Telefono riferito</th><th>Dettaglio / Componente</th><th>CID</th><th>Tipo / Size</th><th>Azioni</th></tr></thead>
        <tbody>${ipfsRows.map((o) => `
          <tr>
            <td>${o.categoria === "IMMAGINE_CV"
              ? `<img class="ipfs-thumb" src="${ipfsObjectUrl(o.cid)}" alt="${esc(o.etichetta || o.cid)}" onclick="openIpfsViewer('${esc(o.cid)}')" />`
              : `<span class="mono muted">${o.categoria === "CERTIFICATO" ? "CERT" : "BUNDLE"}</span>`}</td>
            <td>${formatCatBadge(o.categoria)}</td>
            <td>
              <strong>${esc(o.dispositivoModello || "Non associato")}</strong>
              <div class="mono" style="font-size:10px">${o.dispositivoEprel ? `EPREL ${esc(o.dispositivoEprel)} · ` : ""}${o.codiceUnivoco ? esc(o.codiceUnivoco.slice(0, 13)) + "…" : ""}</div>
            </td>
            <td>
              <strong>${esc(o.componente || o.categoriaLabel || "—")}</strong>
              <div class="muted" style="font-size:11px">${esc(o.etichetta || "")}</div>
            </td>
            <td class="mono" title="${esc(o.cid)}">${esc(o.cid.slice(0, 14))}…</td>
            <td class="mono">${esc(o.mimeType)}<div class="muted" style="font-size:10px">${formatBytes(o.sizeBytes)}</div></td>
            <td style="white-space:nowrap">
              <button class="btn btn-sm btn-cyan" onclick="openIpfsViewer('${esc(o.cid)}')">Visualizza</button>
              <a class="btn btn-sm btn-secondary" style="text-decoration:none" href="${ipfsObjectUrl(o.cid, true)}">Scarica</a>
            </td>
          </tr>`).join("")}
        </tbody>
      </table>
    </div>
  ` : `<div class="muted">Nessun oggetto IPFS corrisponde ai filtri.</div>`;

  // 2) PostgreSQL JSONB completo filtrato
  const pgRows = (postgres || []).filter((r) => {
    if (pgClass !== "ALL" && (r.classeRiparabilitaUE || "").toUpperCase() !== pgClass) return false;
    return matchesQuery(q, r.uuid, r.numeroRegistrazioneEPREL, r.marchio, r.marca, r.identificativoModello, r.modello, r.titolo, r.classeEfficienzaEnergetica, r.classeRiparabilitaUE, r.fornitoreNome, r.gradoProtezioneIP);
  });
  $("postgresExplorer").innerHTML = pgRows.length ? `
    <div class="muted">Visualizzati <strong>${pgRows.length}</strong> su <strong>${postgres.length}</strong> passaporti DPP totali.</div>
    <div class="db-scroll">
      <table class="table">
        <thead><tr><th>EPREL</th><th>Marchio / Modello</th><th>OS</th><th>Energ.</th><th>Rip. UE</th><th>Indice UE (S_DD / S_F / S_T / S_SP / S_SU / S_RI)</th><th>Azioni</th></tr></thead>
        <tbody>${pgRows.map((r) => `
          <tr>
            <td class="mono">${esc(r.numeroRegistrazioneEPREL || "—")}</td>
            <td><strong>${esc(r.marchio || r.marca)}</strong> ${esc(r.identificativoModello || r.modello)}<div class="mono" style="font-size:10px">${esc((r.uuid || "").slice(0, 13))}…</div></td>
            <td>${esc(r.sistemaOperativo || "Android")}</td>
            <td><span class="badge badge-green">${esc(r.classeEfficienzaEnergetica || "—")}</span></td>
            <td><span class="badge badge-cyan">${esc(r.classeRiparabilitaUE || "—")}</span></td>
            <td class="mono"><strong>${fmtNumIt(r.indiceUE)}</strong> (${fmtNumIt(r.punteggioProfonditaSmontaggio)} / ${fmtNumIt(r.punteggioElementiFissaggio)} / ${fmtNumIt(r.punteggioTipoAttrezzi)} / ${fmtNumIt(r.punteggioPezziRicambio)} / ${fmtNumIt(r.punteggioAggiornamentiSoftware)} / ${fmtNumIt(r.punteggioInfoRiparazione)})</td>
            <td><button class="btn btn-sm btn-secondary" onclick="openDppRecordModal('${esc(r.uuid)}')">Scheda UE</button></td>
          </tr>`).join("")}
        </tbody>
      </table>
    </div>
  ` : `<div class="muted">Nessun DPP PostgreSQL corrisponde ai filtri.</div>`;

  // 3) Solana PDA + Transazioni completi filtrati
  const allPdas = solana.devicePdas || [];
  const pdaRows = allPdas.filter((p) => matchesQuery(q, p.pdaAddress, p.deviceSerialHash, p.lifecycleState, p.classeAssegnata, p.percorso, p.ipfsCertCid, p.ipfsImgCid, p.authorityPubkey, p.lastTxSignature));
  const allTxs = solana.transactions || [];
  const txRows = allTxs.filter((t) => matchesQuery(q, t.slot, t.instruction, t.programId, t.pdaAddress, t.signerPubkey, t.signature, t.payloadDigestSha256, t.status));

  $("solanaExplorer").innerHTML = `
    <div class="muted">Slot: <strong>${solana.currentSlot}</strong> · PDA Dispositivi: <strong>${pdaRows.length}/${allPdas.length}</strong> · Transazioni: <strong>${txRows.length}/${allTxs.length}</strong></div>
    <h4 style="margin:12px 0 4px;font-size:13px">PDA Dispositivi (82 byte base)</h4>
    ${pdaRows.length ? `
    <div class="db-scroll" style="max-height:240px">
      <table class="table">
        <thead><tr><th>PDA</th><th>Stato</th><th>Indice R / Classe</th><th>Percorso</th><th>CID Certificato</th><th>CID Bundle CV</th></tr></thead>
        <tbody>${pdaRows.map((p) => `
          <tr>
            <td class="mono" title="${esc(p.pdaAddress)}">${esc((p.pdaAddress || "").slice(0, 14))}…</td>
            <td>${p.lifecycleState ? fmtStateBadge(p.lifecycleState) : "—"}</td>
            <td class="mono">${p.rrrRatingIndex ? fmtNumIt(p.rrrRatingIndex) : "—"} ${esc(p.classeAssegnata || "")}</td>
            <td>${esc(p.percorso || "—")}</td>
            <td>${p.ipfsCertCid ? `<button class="cid-link" onclick="openIpfsViewer('${esc(p.ipfsCertCid)}')">${esc(p.ipfsCertCid.slice(0, 14))}…</button>` : "—"}</td>
            <td>${p.ipfsImgCid ? `<button class="cid-link" onclick="openIpfsViewer('${esc(p.ipfsImgCid)}')">${esc(p.ipfsImgCid.slice(0, 14))}…</button>` : "—"}</td>
          </tr>`).join("")}
        </tbody>
      </table>
    </div>` : `<div class="muted">Nessun PDA corrisponde ai filtri.</div>`}

    <h4 style="margin:14px 0 4px;font-size:13px">Registro Transazioni Firmate Ed25519</h4>
    ${txRows.length ? `
    <div class="db-scroll" style="max-height:300px">
      <table class="table">
        <thead><tr><th>Slot</th><th>Istruzione</th><th>Latenza</th><th>PDA</th><th>Firma Ed25519</th><th>Digest SHA-256</th></tr></thead>
        <tbody>${txRows.map((t) => `
          <tr>
            <td>${t.slot}</td>
            <td><strong>${esc(t.instruction)}</strong></td>
            <td>${t.latencyMs} ms</td>
            <td class="mono" title="${esc(t.pdaAddress)}">${esc((t.pdaAddress || "").slice(0, 14))}…</td>
            <td class="mono" title="${esc(t.signature)}">${esc((t.signature || "").slice(0, 14))}…</td>
            <td class="mono" title="${esc(t.payloadDigestSha256)}">${esc((t.payloadDigestSha256 || "").slice(0, 14))}…</td>
          </tr>`).join("")}
        </tbody>
      </table>
    </div>` : `<div class="muted">Nessuna transazione corrisponde ai filtri.</div>`}
  `;

  $("dbSearchStats").innerHTML = `Risultati totali: <strong>${ipfsRows.length}</strong> IPFS · <strong>${pgRows.length}</strong> PostgreSQL · <strong>${pdaRows.length}</strong> PDA / <strong>${txRows.length}</strong> Tx Solana`;
}

async function openIpfsViewer(cid) {
  const meta = (state.explorer?.ipfs || []).find((o) => o.cid === cid) || { cid, mimeType: "", categoria: "DATI" };
  $("ipfsModalTitle").textContent = meta.etichetta ? `${meta.etichetta} — ${meta.dispositivoModello || ""}` : `Oggetto IPFS (${meta.categoria || "DATI"})`;
  const body = $("ipfsModalBody");
  body.innerHTML = `<div class="muted">Caricamento oggetto <span class="mono">${esc(cid)}</span>…</div>`;
  $("ipfsModal").classList.remove("hidden");

  const metaHtml = `
    <div class="meta-grid" style="margin-bottom:10px">
      <div class="meta-box"><span class="meta-k">CID</span><span class="meta-v mono">${esc(cid)}</span></div>
      <div class="meta-box"><span class="meta-k">Categoria / MIME</span><span class="meta-v">${esc(meta.categoriaLabel || meta.categoria || "—")} · ${esc(meta.mimeType || "—")}</span></div>
      <div class="meta-box"><span class="meta-k">Telefono riferito</span><span class="meta-v">${esc(meta.dispositivoModello || "—")} ${meta.dispositivoEprel ? `(EPREL ${esc(meta.dispositivoEprel)})` : ""} ${meta.componente ? `· ${esc(meta.componente)}` : ""}</span></div>
      <div class="meta-box"><span class="meta-k">SHA-256 attuale</span><span class="meta-v mono">${esc(meta.sha256Current || "—")}</span></div>
    </div>
    <div class="actions" style="margin-bottom:10px">
      <a class="btn btn-sm btn-primary" style="text-decoration:none" href="${ipfsObjectUrl(cid, true)}">Scarica file</a>
    </div>
  `;

  if ((meta.mimeType || "").startsWith("image/") || meta.categoria === "IMMAGINE_CV") {
    body.innerHTML = `${metaHtml}<img class="ipfs-preview-img" src="${ipfsObjectUrl(cid)}" alt="${esc(cid)}" />`;
    return;
  }

  try {
    const res = await fetch(ipfsObjectUrl(cid), { headers: { Authorization: `Bearer ${state.token}` } });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const ct = res.headers.get("Content-Type") || "";
    if (ct.startsWith("image/")) {
      body.innerHTML = `${metaHtml}<img class="ipfs-preview-img" src="${ipfsObjectUrl(cid)}" alt="${esc(cid)}" />`;
      return;
    }
    const text = await res.text();
    let pretty = text;
    let bundleThumbs = "";
    try {
      const obj = JSON.parse(text);
      if (Array.isArray(obj.itemCids) && Array.isArray(obj.componenti)) {
        bundleThumbs = `
          <div class="dpp-section-title">Immagini incluse nel bundle (${obj.itemCids.length})</div>
          <div class="img-grid" style="margin-bottom:12px">
            ${obj.itemCids.map((ic, idx) => `
              <div class="img-card" style="cursor:pointer" onclick="openIpfsViewer('${esc(ic)}')">
                <img src="${ipfsObjectUrl(ic)}" alt="${esc(obj.componenti[idx] || ic)}" />
                <div class="cap"><strong>${esc(obj.componenti[idx] || "Componente")}</strong><div class="mono">${esc(ic.slice(0, 12))}…</div></div>
              </div>`).join("")}
          </div>`;
      }
      const printable = Object.assign({}, obj);
      if (Array.isArray(printable.imagesBase64)) {
        printable.imagesBase64 = printable.imagesBase64.map((s) => `<base64 ${s.length} char>`);
      }
      pretty = JSON.stringify(printable, null, 2);
    } catch {}
    body.innerHTML = `${metaHtml}${bundleThumbs}<pre class="json-pre">${esc(pretty)}</pre>`;
  } catch (e) {
    body.innerHTML = `${metaHtml}<div class="verify-box verify-fail">Errore caricamento oggetto IPFS: ${esc(e.message)}</div>`;
  }
}

function closeIpfsModal() { $("ipfsModal").classList.add("hidden"); }

function openDppRecordModal(uuid) {
  const row = (state.explorer?.postgres || []).find((r) => r.uuid === uuid);
  if (!row) return;
  $("dppModalBody").innerHTML = renderDppSheetHtml(row);
  $("dppModal").classList.remove("hidden");
}

function renderDppSheetHtml(dpp) {
  if (!dpp) return `<div class="muted">Scheda DPP non disponibile.</div>`;
  return `
    <div class="dpp-sheet-head">
      <div>
        <h4 class="dpp-sheet-title">${esc(dpp.marchio || dpp.marca)} — ${esc(dpp.identificativoModello || dpp.modello)}</h4>
        <div class="dpp-sheet-sub">REGOLAMENTO DELEGATO (UE) 2023/1669 · EPREL: ${esc(dpp.numeroRegistrazioneEPREL || "n/d")}</div>
        ${dpp.dataImmissioneMercatoUE ? `<div class="muted">Immesso sul mercato UE dal ${esc(dpp.dataImmissioneMercatoUE)}</div>` : ""}
      </div>
      <div style="text-align:right">
        <span class="badge badge-green">Energ. ${esc(dpp.classeEfficienzaEnergetica || "—")}</span>
        <span class="badge badge-cyan">Rip. UE ${esc(dpp.classeRiparabilitaUE || "—")} (${fmtNumIt(dpp.indiceUE)})</span>
        ${dpp.qrUrlEPREL ? `<div class="mono" style="margin-top:4px">${esc(dpp.qrUrlEPREL)}</div>` : ""}
      </div>
    </div>
    <div class="dpp-section-title">3. Parametri generali del prodotto (punti 4–18)</div>
    <table class="dpp-table">
      <tr><td>4. Tipo di dispositivo</td><td>${esc(dpp.tipoDispositivo || "Smartphone")}</td></tr>
      <tr><td>5. Sistema operativo</td><td>${esc(dpp.sistemaOperativo || "Android")}</td></tr>
      <tr><td>6. Classe di efficienza energetica</td><td>${esc(dpp.classeEfficienzaEnergetica || "n/a")}</td></tr>
      <tr><td>7. Batteria sostituibile da parte dell'utente</td><td>${fmtBool(dpp.batteriaSostituibileUtente)}</td></tr>
      <tr><td>8. Durata batteria per ciclo (END_device [h])</td><td>${dpp.durataBatteriaPerCicloOre ?? "n/a"}</td></tr>
      <tr><td>9. Durata batteria in cicli</td><td>${dpp.durataBatteriaCicli ?? "n/a"}</td></tr>
      <tr><td>10. Capacità nominale batteria (C_rated [mAh])</td><td>${dpp.capacitaNominaleBatteriaMah ?? "n/a"}</td></tr>
      <tr><td>11. Commercializzato con custodia protettiva</td><td>${fmtBool(dpp.commercializzatoConCustodiaProtettiva)}</td></tr>
      <tr><td>12. Cadute libere senza difetti [n]</td><td>${dpp.caduteLibereSenzaDifetti ?? "n/a"}</td></tr>
      <tr><td>13. Cadute libere stato esteso [n]</td><td>${dpp.caduteLibereStatoEsteso ?? "n/a"}</td></tr>
      <tr><td>14. Classe affidabilità caduta libera</td><td>${esc(dpp.classeAffidabilitaCadutaLibera || "n/a")}</td></tr>
      <tr><td>15. Grado di protezione IP</td><td>${esc(dpp.gradoProtezioneIP || "n/a")}</td></tr>
      <tr><td>16. Profondità immersione acqua [m]</td><td>${fmtNumIt(dpp.profonditaImmersioneAcquaMetri)}</td></tr>
      <tr><td>17. Resistenza graffi schermo (Mohs)</td><td>${dpp.resistenzaGraffiMohs ?? "n/a"}</td></tr>
      <tr><td>18. Caricabatterie (Potenza [W] / Presa)</td><td>${dpp.caricabatteriePotenzaRichiestaW ?? "n/a"} W · ${esc(dpp.caricabatterieTipoPresa || "USB-C")}</td></tr>
    </table>
    <div class="dpp-section-title">Informazioni sulla riparabilità (punti 19–24)</div>
    <table class="dpp-table">
      <tr><td>19. Aggiornamenti OS/sicurezza minimi [anni]</td><td>${dpp.anniAggiornamentiOSGarantiti ?? "n/a"}</td></tr>
      <tr><td>20. Classe di riparabilità</td><td><strong>${esc(dpp.classeRiparabilitaUE || "n/a")}</strong></td></tr>
      <tr><td>21. Indice di riparabilità</td><td><strong>${fmtNumIt(dpp.indiceUE)}</strong></td></tr>
      <tr><td>21a. Profondità di smontaggio (S_DD)</td><td>${fmtNumIt(dpp.punteggioProfonditaSmontaggio)}</td></tr>
      <tr><td>21b. Elementi di fissaggio (S_F)</td><td>${fmtNumIt(dpp.punteggioElementiFissaggio)}</td></tr>
      <tr><td>21c. Tipo di attrezzi (S_T)</td><td>${fmtNumIt(dpp.punteggioTipoAttrezzi)}</td></tr>
      <tr><td>21d. Pezzi di ricambio (S_SP)</td><td>${fmtNumIt(dpp.punteggioPezziRicambio)}</td></tr>
      <tr><td>21e. Durata aggiornamenti software (S_SU)</td><td>${fmtNumIt(dpp.punteggioAggiornamentiSoftware)}</td></tr>
      <tr><td>21f. Informazioni sulla riparazione (S_RI)</td><td>${fmtNumIt(dpp.punteggioInfoRiparazione)}</td></tr>
      <tr><td>22. Link pezzi di ricambio</td><td>${dpp.linkDisponibilitaPezziRicambio ? `<span class="dpp-link">${esc(dpp.linkDisponibilitaPezziRicambio)}</span>` : "n/a"}</td></tr>
      <tr><td>23. Link istruzioni riparazione</td><td>${dpp.linkIstruzioniRiparazione ? `<span class="dpp-link">${esc(dpp.linkIstruzioniRiparazione)}</span>` : "n/a"}</td></tr>
      <tr><td>24. Link prezzi indicativi</td><td>${dpp.linkPrezziIndicativi ? `<span class="dpp-link">${esc(dpp.linkPrezziIndicativi)}</span>` : "n/a"}</td></tr>
    </table>
    <div class="dpp-section-title">Informazioni supplementari &amp; Fornitore (punto 25)</div>
    <table class="dpp-table">
      <tr><td>25. Garanzia minima fornitore [mesi]</td><td>${dpp.durataMinimaGaranziaMesi ?? "n/a"}</td></tr>
      <tr><td>Fornitore</td><td>${esc(dpp.fornitoreNome || "n/a")}</td></tr>
      <tr><td>Assistenza</td><td>${esc(dpp.assistenzaNome || "n/a")} · ${esc(dpp.assistenzaEmail || "n/a")} · ${esc(dpp.assistenzaTelefono || "n/a")}</td></tr>
      <tr><td>Indirizzo</td><td>${esc(dpp.assistenzaIndirizzo || "n/a")}</td></tr>
    </table>
  `;
}

function openDppModal(id) {
  const dev = state.devices.find((d) => d.codiceUnivoco === id);
  if (!dev || !dev.dpp) return;
  $("dppModalBody").innerHTML = renderDppSheetHtml(dev.dpp);
  $("dppModal").classList.remove("hidden");
}
function closeDppModal() { $("dppModal").classList.add("hidden"); }

function renderPresets() {
  const sel = $("presetDpp");
  if (!sel || sel.options.length > 0) return;
  sel.innerHTML = state.presets.map((p, i) => `<option value="${i}">${esc(p.label)}</option>`).join("");
  if (state.presets[0]) {
    $("qrPayload").value = state.presets[0].qrPayload;
    $("eprelUrlInput").value = state.presets[0].qrUrlEPREL || "";
  }
}

async function previewDpp(payloadText) {
  try {
    const res = await api("/api/dpp/parse-preview", { method: "POST", body: JSON.stringify({ qrPayload: payloadText }) });
    const box = $("dppPreviewBox");
    box.classList.remove("hidden");
    box.innerHTML = renderDppSheetHtml(res.dpp);
    showToast(`Scheda UE 2023/1669 validata (EPREL ${res.dpp.numeroRegistrazioneEPREL || "JSON"})`);
  } catch (e) {
    showToast(e.message, true);
  }
}

// ---- AUTH EVENTS ----
async function doLogin(username, password) {
  try {
    const res = await api("/api/auth/login", { method: "POST", body: JSON.stringify({ username, password }) });
    saveSession(res.token, res.user);
    await enterApp();
    showToast(`Accesso effettuato come ${res.user.username} (${res.user.ruolo})`);
  } catch (e) {
    showAuthScreen(e.message);
  }
}

async function quickLogin(username) {
  await doLogin(username, "password123");
}

$("btnAuthTabLogin").addEventListener("click", () => {
  $("btnAuthTabLogin").classList.add("active");
  $("btnAuthTabRegister").classList.remove("active");
  $("loginForm").classList.remove("hidden");
  $("registerForm").classList.add("hidden");
  $("authError").classList.add("hidden");
});

$("btnAuthTabRegister").addEventListener("click", () => {
  $("btnAuthTabRegister").classList.add("active");
  $("btnAuthTabLogin").classList.remove("active");
  $("registerForm").classList.remove("hidden");
  $("loginForm").classList.add("hidden");
  $("authError").classList.add("hidden");
});

$("loginForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  await doLogin($("loginUsername").value.trim(), $("loginPassword").value);
});

$("registerForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    const res = await api("/api/auth/register", {
      method: "POST",
      body: JSON.stringify({
        username: $("regUsername").value.trim(),
        email: $("regEmail").value.trim(),
        password: $("regPassword").value,
      }),
    });
    saveSession(res.token, res.user);
    await enterApp();
    showToast(`Account Utente creato e registrato on-chain!`);
  } catch (err) {
    showAuthScreen(err.message);
  }
});

$("btnLogout").addEventListener("click", async () => {
  try { await api("/api/auth/logout", { method: "POST" }); } catch {}
  clearSession();
  showAuthScreen();
});

// ---- ACTION EVENTS ----
$("presetDpp").addEventListener("change", (e) => {
  const p = state.presets[Number(e.target.value)];
  if (p) {
    $("qrPayload").value = p.qrPayload;
    $("eprelUrlInput").value = p.qrUrlEPREL || "";
    previewDpp(p.qrPayload);
  }
});
$("btnResolveEprel").addEventListener("click", () => {
  const url = $("eprelUrlInput").value.trim();
  if (!url) return showToast("Inserisci un URL QR o numero EPREL.", true);
  $("qrPayload").value = url;
  previewDpp(url);
});
$("btnPreviewDpp").addEventListener("click", () => previewDpp($("qrPayload").value));
$("opDeviceId").addEventListener("change", updateOpStatus);

$("btnConferisci").addEventListener("click", async () => {
  try {
    const questionario = {
      accensione: $("qAccensione").value,
      schermo: $("qSchermo").value,
      batteria: $("qBatteria").value,
      schedaMadre: $("qScheda").value,
      sensori: $("qSensori").value,
    };
    const dev = await api("/api/devices/conferisci", {
      method: "POST",
      body: JSON.stringify({ qrPayload: $("qrPayload").value, questionario }),
    });
    const box = $("conferisciResult");
    box.classList.remove("hidden");
    box.innerHTML = `<strong>Dispositivo registrato!</strong><br/>Codice univoco da inserire nel pacco: <span class="mono">${esc(dev.codiceUnivoco)}</span><br/>Indirizzo hub: <em>${esc(dev.spedizione.indirizzoAzienda)}</em>`;
    showToast("Dispositivo registrato e DPP salvato su PostgreSQL!");
    await refreshWorkspace();
    $("shipDeviceId").value = dev.codiceUnivoco;
  } catch (e) { showToast(e.message, true); }
});

$("btnSpedisci").addEventListener("click", async () => {
  try {
    const id = $("shipDeviceId").value;
    if (!id) return showToast("Seleziona un dispositivo registrato.", true);
    await api(`/api/devices/${id}/spedizione`, {
      method: "POST",
      body: JSON.stringify({ corriere: $("shipCarrier").value, tracking: $("shipTracking").value }),
    });
    showToast("Spedizione registrata! Stato aggiornato a SPEDITO.");
    await refreshWorkspace();
  } catch (e) { showToast(e.message, true); }
});

$("btnRicezione").addEventListener("click", async () => {
  try {
    await api(`/api/devices/${$("opDeviceId").value}/ricezione`, { method: "POST" });
    showToast("Pacco preso in carico dall'operatore (IN_VERIFICA).");
    await refreshWorkspace();
  } catch (e) { showToast(e.message, true); }
});

$("btnWiping").addEventListener("click", async () => {
  try {
    const cert = await api(`/api/devices/${$("opDeviceId").value}/wiping`, {
      method: "POST",
      body: JSON.stringify({
        durataMinuti: Number($("wipeDurata").value),
        badSectors: Number($("wipeBadSectors").value),
        guastoHardware: $("wipeGuasto").checked,
        residuiDati: $("wipeResidui").checked,
      }),
    });
    showToast(`Data Wiping certificato e notarizzato! CID: ${cert.cidIPFSCertificato.slice(0, 12)}…`);
    await refreshWorkspace();
  } catch (e) {
    showToast(e.message, true);
    await refreshWorkspace();
  }
});

$("btnGuastoLoopB").addEventListener("click", async () => {
  try {
    const id = $("opDeviceId").value;
    if (!id) return showToast("Seleziona un dispositivo in lavorazione.", true);
    const motivo = $("hwFaultMotivo").value.trim();
    await api(`/api/devices/${id}/guasto-loop-b`, {
      method: "POST",
      body: JSON.stringify({ motivo }),
    });
    $("hwFaultMotivo").value = "";
    showToast("Dispositivo instradato direttamente a Loop B per guasto hardware (R=1,00, CLASSE_E).");
    await refreshWorkspace();
  } catch (e) {
    showToast(e.message, true);
  }
});

$("btnCvModeUpload").addEventListener("click", () => setCvMode("UPLOAD"));
$("btnCvModePreset").addEventListener("click", () => setCvMode("PRESET"));
$("btnSelectBulkImages").addEventListener("click", () => $("cvBulkInput").click());
$("cvBulkInput").addEventListener("change", async () => {
  const files = $("cvBulkInput").files;
  await handleBulkFiles(files);
  $("cvBulkInput").value = "";
});
$("btnClearCvUploads").addEventListener("click", () => {
  state.cvUploads = {};
  renderCvUploadGrid();
  showToast("Immagini rimosse dagli slot.");
});
$("cvDropZone").addEventListener("click", () => $("cvBulkInput").click());
$("cvDropZone").addEventListener("keydown", (ev) => {
  if (ev.key === "Enter" || ev.key === " ") {
    ev.preventDefault();
    $("cvBulkInput").click();
  }
});
$("cvDropZone").addEventListener("dragover", (ev) => {
  ev.preventDefault();
  $("cvDropZone").classList.add("dragover");
});
$("cvDropZone").addEventListener("dragleave", () => $("cvDropZone").classList.remove("dragover"));
$("cvDropZone").addEventListener("drop", async (ev) => {
  ev.preventDefault();
  $("cvDropZone").classList.remove("dragover");
  await handleBulkFiles(ev.dataTransfer?.files);
});

$("btnAnalizzaCV").addEventListener("click", async () => {
  const id = $("opDeviceId").value;
  if (!id) return showToast("Seleziona un dispositivo in lavorazione.", true);

  const hitlOverrides = {};
  if ($("hitlEnable").checked) {
    const compKey = $("hitlComponente") ? $("hitlComponente").value : "BATTERIA";
    hitlOverrides[compKey] = Number($("hitlBatteria").value);
  }

  let payload;
  if (state.cvMode === "UPLOAD") {
    const imagesBase64 = {};
    const missing = [];
    for (const comp of CV_COMPONENTS) {
      if (state.cvUploads[comp.key]?.dataUrl) {
        imagesBase64[comp.key] = state.cvUploads[comp.key].dataUrl;
      } else {
        missing.push(comp.key);
      }
    }
    const uploadedCount = Object.keys(imagesBase64).length;
    const fillMissing = $("cvFillMissing").checked;
    if (!fillMissing && missing.length > 0) {
      return showToast(`Carica tutte e 6 le immagini (mancano: ${missing.join(", ")}).`, true);
    }
    if (fillMissing && uploadedCount === 0) {
      return showToast("Carica almeno un'immagine oppure passa a \"Scenario demo (preset)\".", true);
    }
    payload = {
      mode: "UPLOAD",
      imagesBase64,
      fillMissingWithDemo: fillMissing,
      hitlOverrides,
    };
  } else {
    payload = {
      mode: "PRESET",
      preset: $("cvPreset").value,
      hitlOverrides,
    };
  }

  const btn = $("btnAnalizzaCV");
  const prevLabel = btn.textContent;
  btn.disabled = true;
  btn.textContent = "Analisi CV in corso...";
  try {
    const res = await api(`/api/devices/${id}/cv-analisi`, {
      method: "POST",
      body: JSON.stringify(payload),
    });
    const idx = res.indice;
    const dets = res.analisiCV.rilevazioni || [];
    const out = $("cvOutput");
    out.classList.remove("hidden");
    out.innerHTML = `
      <h3>Risultato Analisi CV &amp; Indice di Riparabilità R</h3>
      <div class="meta-grid" style="margin-bottom:10px">
        <div class="meta-box"><span class="meta-k">Indice UE</span><span class="meta-v">${fmtNumIt(idx.indiceUE)}</span></div>
        <div class="meta-box"><span class="meta-k">Danno Totale / Salute Residua</span><span class="meta-v">${fmtNumIt(idx.dannoTotale, 3)} / ${fmtNumIt(idx.saluteResidua, 3)}</span></div>
        <div class="meta-box"><span class="meta-k">Indice R finale</span><span class="meta-v ${idx.valoreR >= 2.6 ? "green" : "amber"}">${fmtNumIt(idx.valoreR)} (${esc(idx.classeAssegnata)})</span></div>
        <div class="meta-box"><span class="meta-k">Percorso instradato</span><span class="meta-v">${esc(idx.percorso)}</span></div>
      </div>
      ${idx.regolaCriticaSchedaMadreAttivata ? `<div class="verify-box verify-fail"><strong>Regola critica Scheda Madre attivata</strong>: gravità ≥ 0,80 ⇒ R = 1,00 (Classe E, Loop B).</div>` : ""}
      <div class="img-grid">
        ${dets.map((d) => `
          <div class="img-card">
            <img src="/api/devices/${id}/image/${d.componente}?token=${encodeURIComponent(state.token)}&t=${Date.now()}" alt="${esc(d.componente)}" />
            <div class="cap"><strong>${esc(d.componente)}</strong><br/>${esc(d.tipoDifetto)} · g=${fmtNumIt(d.gravita)} · conf=${fmtNumIt(d.confidenza)} ${d.hitlModificato ? `<span class="badge badge-amber">HITL</span>` : ""}</div>
          </div>`).join("")}
      </div>
    `;
    showToast(`Analisi CV completata: ${idx.classeAssegnata} → ${idx.percorso}`);
    await refreshWorkspace();
  } catch (e) {
    showToast(e.message, true);
  } finally {
    btn.disabled = false;
    btn.textContent = prevLabel;
  }
});

$("btnCreateUser").addEventListener("click", async () => {
  try {
    await api("/api/admin/users", {
      method: "POST",
      body: JSON.stringify({
        username: $("newUserName").value.trim(),
        email: $("newUserEmail").value.trim(),
        password: $("newUserPwd").value,
        ruolo: $("newUserRole").value,
      }),
    });
    showToast("Nuovo account operativo creato e registrato su Solana!");
    $("newUserName").value = "";
    $("newUserEmail").value = "";
    await loadAdminUsers();
  } catch (e) { showToast(e.message, true); }
});

// ---- EVENTI EXPLORER GLOBALE DATABASE ----
$("dbSearchInput")?.addEventListener("input", renderExplorerViews);
$("ipfsDeviceFilter")?.addEventListener("change", renderExplorerViews);
$("ipfsCategoryFilter")?.addEventListener("change", renderExplorerViews);
$("pgClassFilter")?.addEventListener("change", renderExplorerViews);
$("btnExplorerRefresh")?.addEventListener("click", loadExplorers);
$("btnExplorerClear")?.addEventListener("click", () => {
  $("dbSearchInput").value = "";
  if ($("ipfsDeviceFilter")) $("ipfsDeviceFilter").value = "ALL";
  $("ipfsCategoryFilter").value = "ALL";
  $("pgClassFilter").value = "ALL";
  state.explorerDbFilter = "ALL";
  document.querySelectorAll("#dbFilterPills .db-pill").forEach((b) => b.classList.toggle("active", b.dataset.db === "ALL"));
  renderExplorerViews();
});
document.querySelectorAll("#dbFilterPills .db-pill").forEach((btn) => {
  btn.addEventListener("click", () => {
    state.explorerDbFilter = btn.dataset.db;
    document.querySelectorAll("#dbFilterPills .db-pill").forEach((b) => b.classList.toggle("active", b === btn));
    renderExplorerViews();
  });
});

// ---- BOOTSTRAP SESSIONE ----
(async function init() {
  const saved = sessionStorage.getItem(SESSION_KEY);
  if (saved) {
    try {
      const parsed = JSON.parse(saved);
      state.token = parsed.token;
      const me = await api("/api/auth/me");
      state.user = me.user;
      await enterApp();
      return;
    } catch {
      clearSession();
    }
  }
  showAuthScreen();
})();
