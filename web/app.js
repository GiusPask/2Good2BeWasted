let state = {
  users: [],
  devices: [],
  activeUser: "utente",
  presets: [],
};

const $ = (id) => document.getElementById(id);

function showToast(msg, isError = false) {
  const el = $("toast");
  el.textContent = msg;
  el.className = isError ? "toast error" : "toast";
  el.classList.remove("hidden");
  clearTimeout(window._toastTimer);
  window._toastTimer = setTimeout(() => el.classList.add("hidden"), 4200);
}

async function api(url, opts = {}) {
  const headers = Object.assign({ "Content-Type": "application/json", "X-Demo-User": state.activeUser }, opts.headers || {});
  const res = await fetch(url, Object.assign({}, opts, { headers }));
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `HTTP ${res.status}`);
  }
  return data;
}

function fmtStateBadge(stato) {
  if (stato === "COMPLETATO") return `<span class="badge badge-green">${stato}</span>`;
  if (stato.includes("LOOP_A")) return `<span class="badge badge-cyan">${stato}</span>`;
  if (stato.includes("LOOP_B")) return `<span class="badge badge-amber">${stato}</span>`;
  if (stato === "SANITIZZATO") return `<span class="badge badge-green">${stato}</span>`;
  return `<span class="badge badge-cyan">${stato}</span>`;
}

function esc(s) {
  return String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}

async function loadAll() {
  const [users, devices, solana, presets] = await Promise.all([
    api("/api/auth/users"),
    api("/api/devices"),
    api("/api/explorer/solana"),
    api("/api/dpp/presets"),
  ]);
  state.users = users;
  state.devices = devices;
  state.presets = presets;

  renderRoleSelect();
  renderPresets();
  renderKpis(devices, solana);
  renderDevices(devices);
  renderDeviceSelects(devices);
  renderUsersTable(users);
}

function renderRoleSelect() {
  const sel = $("roleSelect");
  const prev = sel.value || state.activeUser;
  sel.innerHTML = state.users.map(u => `<option value="${esc(u.username)}">${esc(u.username)} (${esc(u.ruolo)})</option>`).join("");
  if (state.users.some(u => u.username === prev)) sel.value = prev;
  state.activeUser = sel.value || "utente";
  const current = state.users.find(u => u.username === state.activeUser);
  $("roleBadge").textContent = current ? current.ruolo : "UTENTE";

  const adminSel = $("adminUserSelect");
  adminSel.innerHTML = state.users.map(u => `<option value="${esc(u.username)}">${esc(u.username)} — ${esc(u.ruolo)}</option>`).join("");
}

function fmtBool(v) {
  return v ? "Sì" : "No";
}

function fmtNumIt(v, dec = 2) {
  if (v === null || v === undefined) return "n/a";
  return Number(v).toFixed(dec).replace(".", ",");
}

function renderDppSheetHtml(dpp) {
  if (!dpp) return `<div class="muted">Scheda DPP non disponibile.</div>`;
  const calc = dpp.indiceUECalcolato !== null && dpp.indiceUECalcolato !== undefined
    ? ` (verifica formula UE: ${fmtNumIt(dpp.indiceUECalcolato)})`
    : "";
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
      <tr><td>8. Durata della batteria per ciclo (END_device [h])</td><td>${dpp.durataBatteriaPerCicloOre ?? "n/a"}</td></tr>
      <tr><td>9. Durata della batteria in cicli</td><td>${dpp.durataBatteriaCicli ?? "n/a"}</td></tr>
      <tr><td>10. Capacità nominale della batteria (C_rated [mAh])</td><td>${dpp.capacitaNominaleBatteriaMah ?? "n/a"}</td></tr>
      <tr><td>11. Commercializzato con custodia protettiva</td><td>${fmtBool(dpp.commercializzatoConCustodiaProtettiva)}</td></tr>
      <tr><td>12. Prova caduta libera ripetuta [n]</td><td>${dpp.caduteLibereSenzaDifetti ?? "n/a"}</td></tr>
      <tr><td>13. Prova caduta libera in stato completamente esteso [n]</td><td>${dpp.caduteLibereStatoEsteso ?? "n/a"}</td></tr>
      <tr><td>14. Classe di affidabilità caduta libera</td><td>${esc(dpp.classeAffidabilitaCadutaLibera || "n/a")}</td></tr>
      <tr><td>15. Grado di protezione da agenti esterni</td><td>${esc(dpp.gradoProtezioneIP || "n/a")}</td></tr>
      <tr><td>16. Profondità di immersione in acqua [m]</td><td>${fmtNumIt(dpp.profonditaImmersioneAcquaMetri)}</td></tr>
      <tr><td>17. Resistenza ai graffi dello schermo (Mohs)</td><td>${dpp.resistenzaGraffiMohs ?? "n/a"}</td></tr>
      <tr><td>18. Caricabatterie (Potenza [W] / Presa)</td><td>${dpp.caricabatteriePotenzaRichiestaW ?? "n/a"} W · ${esc(dpp.caricabatterieTipoPresa || "USB-C")}</td></tr>
    </table>

    <div class="dpp-section-title">Informazioni sulla riparabilità (punti 19–24)</div>
    <table class="dpp-table">
      <tr><td>19. Disponibilità minima aggiornamenti OS e sicurezza [anni]</td><td>${dpp.anniAggiornamentiOSGarantiti ?? "n/a"}</td></tr>
      <tr><td>20. Classe di riparabilità</td><td><strong>${esc(dpp.classeRiparabilitaUE || "n/a")}</strong></td></tr>
      <tr><td>21. Indice di riparabilità</td><td><strong>${fmtNumIt(dpp.indiceUE)}</strong><span class="muted">${esc(calc)}</span></td></tr>
      <tr><td>21a. Profondità di smontaggio (S_DD)</td><td>${fmtNumIt(dpp.punteggioProfonditaSmontaggio)}</td></tr>
      <tr><td>21b. Tipo di elementi di fissaggio (S_F)</td><td>${fmtNumIt(dpp.punteggioElementiFissaggio)}</td></tr>
      <tr><td>21c. Tipo di attrezzi (S_T)</td><td>${fmtNumIt(dpp.punteggioTipoAttrezzi)}</td></tr>
      <tr><td>21d. Pezzi di ricambio (S_SP)</td><td>${fmtNumIt(dpp.punteggioPezziRicambio)}</td></tr>
      <tr><td>21e. Durata aggiornamenti software (S_SU)</td><td>${fmtNumIt(dpp.punteggioAggiornamentiSoftware)}</td></tr>
      <tr><td>21f. Informazioni sulla riparazione (S_RI)</td><td>${fmtNumIt(dpp.punteggioInfoRiparazione)}</td></tr>
      <tr><td>22. Disponibilità pezzi di ricambio</td><td>${dpp.linkDisponibilitaPezziRicambio ? `<span class="dpp-link">${esc(dpp.linkDisponibilitaPezziRicambio)}</span>` : "n/a"}</td></tr>
      <tr><td>23. Istruzioni per le riparazioni</td><td>${dpp.linkIstruzioniRiparazione ? `<span class="dpp-link">${esc(dpp.linkIstruzioniRiparazione)}</span>` : "n/a"}</td></tr>
      <tr><td>24. Prezzi indicativi ante imposte</td><td>${dpp.linkPrezziIndicativi ? `<span class="dpp-link">${esc(dpp.linkPrezziIndicativi)}</span>` : "n/a"}</td></tr>
    </table>

    <div class="dpp-section-title">Informazioni supplementari &amp; Fornitore (punto 25)</div>
    <table class="dpp-table">
      <tr><td>25. Durata minima garanzia fornitore [mesi]</td><td>${dpp.durataMinimaGaranziaMesi ?? "n/a"}</td></tr>
      <tr><td>Fornitore</td><td>${esc(dpp.fornitoreNome || "n/a")}</td></tr>
      <tr><td>Assistenza (Nome / E-mail / Tel.)</td><td>${esc(dpp.assistenzaNome || "n/a")} · ${esc(dpp.assistenzaEmail || "n/a")} · ${esc(dpp.assistenzaTelefono || "n/a")}</td></tr>
      <tr><td>Indirizzo assistenza</td><td>${esc(dpp.assistenzaIndirizzo || "n/a")}</td></tr>
    </table>
  `;
}

function openDppModal(deviceId) {
  const dev = state.devices.find(d => d.codiceUnivoco === deviceId);
  if (!dev || !dev.dpp) return;
  $("dppModalBody").innerHTML = renderDppSheetHtml(dev.dpp);
  $("dppModal").classList.remove("hidden");
}

function closeDppModal() {
  $("dppModal").classList.add("hidden");
}

async function previewDpp(payloadText) {
  try {
    const res = await api("/api/dpp/parse-preview", {
      method: "POST",
      body: JSON.stringify({ qrPayload: payloadText }),
    });
    const box = $("dppPreviewBox");
    box.classList.remove("hidden");
    box.innerHTML = renderDppSheetHtml(res.dpp);
    showToast(`Scheda UE 2023/1669 validata (EPREL ${res.dpp.numeroRegistrazioneEPREL || "JSON"})`);
  } catch (e) {
    showToast(e.message, true);
  }
}

function renderPresets() {
  const sel = $("presetDpp");
  if (sel.options.length === 0) {
    sel.innerHTML = state.presets.map((p, i) => `<option value="${i}">${esc(p.label)}</option>`).join("");
    if (state.presets[0]) {
      $("qrPayload").value = state.presets[0].qrPayload;
      $("eprelUrlInput").value = state.presets[0].qrUrlEPREL || "";
    }
  }
}

function renderKpis(devices, solana) {
  $("kpiDevices").textContent = devices.length;
  $("kpiLoopA").textContent = devices.filter(d => d.indiceRiparabilita && d.indiceRiparabilita.percorso === "LOOP_A_RICONDIZIONAMENTO").length;
  $("kpiLoopB").textContent = devices.filter(d => d.indiceRiparabilita && d.indiceRiparabilita.percorso === "LOOP_B_RICICLO_MATERIE_PRIME").length;
  $("kpiTx").textContent = solana.totalTransactions ?? 0;
}

function renderDevices(devices) {
  const wrap = $("devicesList");
  if (!devices.length) {
    wrap.innerHTML = `<div class="card muted">Nessun dispositivo presente.</div>`;
    return;
  }
  wrap.innerHTML = devices.map(d => {
    const idx = d.indiceRiparabilita;
    const cert = d.certificatoSanitizzazione;
    const dpp = d.dpp;
    const canVerify = cert && cert.cidIPFSCertificato;
    const canCompleteA = d.stato === "INSTRADATO_LOOP_A";
    const canCompleteB = d.stato === "INSTRADATO_LOOP_B";
    return `
      <article class="device-card">
        <div class="device-head">
          <div>
            <h3 class="device-title">${esc(d.modello)}</h3>
            <div class="mono">UUID: ${esc(d.codiceUnivoco)}</div>
          </div>
          ${fmtStateBadge(d.stato)}
        </div>
        <div class="meta-grid">
          <div class="meta-box">
            <span class="meta-k">DPP UE 2023/1669</span>
            <span class="meta-v">${dpp ? `EPREL ${esc(dpp.numeroRegistrazioneEPREL || "n/d")} · Cl. ${esc(dpp.classeRiparabilitaUE || "—")} (${fmtNumIt(dpp.indiceUE)})` : "—"}</span>
          </div>
          <div class="meta-box">
            <span class="meta-k">Indice Riparabilità R</span>
            <span class="meta-v">${idx ? `${fmtNumIt(idx.valoreR)} (${esc(idx.classeAssegnata)})` : "In attesa CV"}</span>
          </div>
          <div class="meta-box">
            <span class="meta-k">Percorso</span>
            <span class="meta-v">${idx ? (idx.percorso.includes("LOOP_A") ? "Loop A — Riuso" : "Loop B — Riciclo") : "—"}</span>
          </div>
          <div class="meta-box">
            <span class="meta-k">Sanitizzazione NIST</span>
            <span class="meta-v">${cert && cert.wipingSuperato ? `OK (${cert.durataMinuti} min)` : "Da eseguire"}</span>
          </div>
        </div>
        ${d.noteEsito ? `<div class="muted">${esc(d.noteEsito)}</div>` : ""}
        <div class="actions">
          ${dpp ? `<button class="btn btn-sm btn-secondary" onclick="openDppModal('${d.codiceUnivoco}')">Scheda UE 2023/1669</button>` : ""}
          ${canVerify ? `<button class="btn btn-sm btn-primary" onclick="verifyCert('${d.codiceUnivoco}')">Verifica Integrità (CU-20)</button>` : ""}
          ${canVerify ? `<button class="btn btn-sm btn-danger" onclick="tamperCert('${d.codiceUnivoco}')">Simula Tamper 1-bit</button>` : ""}
          ${canCompleteA ? `<button class="btn btn-sm btn-cyan" onclick="completeLoop('${d.codiceUnivoco}', 'ricondizionatore')">Completa Loop A</button>` : ""}
          ${canCompleteB ? `<button class="btn btn-sm btn-amber" onclick="completeLoop('${d.codiceUnivoco}', 'riciclatore')">Completa Loop B</button>` : ""}
        </div>
        <div id="verify-${d.codiceUnivoco}"></div>
      </article>
    `;
  }).join("");
}

function renderDeviceSelects(devices) {
  const opts = devices.map(d => `<option value="${d.codiceUnivoco}">${esc(d.modello)} [${esc(d.stato)}]</option>`).join("");
  const prevShip = $("shipDeviceId").value;
  const prevOp = $("opDeviceId").value;
  $("shipDeviceId").innerHTML = opts;
  $("opDeviceId").innerHTML = opts;
  if (devices.some(d => d.codiceUnivoco === prevShip)) $("shipDeviceId").value = prevShip;
  if (devices.some(d => d.codiceUnivoco === prevOp)) $("opDeviceId").value = prevOp;
  updateOpStatus();
}

function updateOpStatus() {
  const id = $("opDeviceId").value;
  const d = state.devices.find(x => x.codiceUnivoco === id);
  $("opDeviceStatus").innerHTML = d
    ? `Stato attuale: ${fmtStateBadge(d.stato)} · PDA: <span class="mono">${esc(d.pdaSolana)}</span>`
    : "";
}

async function verifyCert(id) {
  try {
    const v = await api(`/api/devices/${id}/verifica-integrita`);
    const cls = v.integro ? "verify-ok" : "verify-fail";
    $(`verify-${id}`).innerHTML = `
      <div class="verify-box ${cls}">
        <strong>${esc(v.badge)}</strong>
        <div class="mono">Locale:   ${esc(v.hashLocaleSHA256)}</div>
        <div class="mono">On-chain: ${esc(v.hashOnChainSHA256)}</div>
        <div class="mono">CID IPFS: ${esc(v.cidIPFS)}</div>
      </div>
    `;
    showToast(v.badge, !v.integro);
  } catch (e) {
    showToast(e.message, true);
  }
}

async function tamperCert(id) {
  try {
    await api(`/api/devices/${id}/demo-tamper`, { method: "POST" });
    showToast("Manomissione di 1 bit simulata su IPFS. Ora clicca 'Verifica Integrità'.", true);
    await verifyCert(id);
  } catch (e) {
    showToast(e.message, true);
  }
}

async function completeLoop(id, actorUsername) {
  try {
    await api(`/api/devices/${id}/completa-loop`, {
      method: "POST",
      headers: { "X-Demo-User": actorUsername },
      body: JSON.stringify({ esitoPositivo: true, note: `Ciclo completato e certificato on-chain da ${actorUsername}.` }),
    });
    showToast("Ciclo completato e registrato su Solana!");
    await loadAll();
  } catch (e) {
    showToast(e.message, true);
  }
}

async function loadExplorers() {
  const [solana, ipfs, pg, notifs] = await Promise.all([
    api("/api/explorer/solana"),
    api("/api/explorer/ipfs"),
    api("/api/explorer/postgres"),
    api("/api/notifications"),
  ]);

  $("solanaExplorer").innerHTML = `
    <div class="muted">Slot corrente: <strong>${solana.currentSlot}</strong> · PDA Dispositivi: <strong>${solana.totalDevicePdas}</strong> · Tx: <strong>${solana.totalTransactions}</strong></div>
    <table class="table">
      <thead><tr><th>Slot</th><th>Istruzione</th><th>Latenza</th><th>PDA</th></tr></thead>
      <tbody>${(solana.transactions || []).slice(0, 12).map(t => `
        <tr>
          <td>${t.slot}</td>
          <td>${esc(t.instruction)}</td>
          <td>${t.latencyMs} ms</td>
          <td class="mono">${esc((t.pdaAddress || "").slice(0, 14))}…</td>
        </tr>`).join("")}
      </tbody>
    </table>
  `;

  $("ipfsExplorer").innerHTML = `
    <div class="muted">Oggetti archiviati: <strong>${ipfs.length}</strong></div>
    <table class="table">
      <thead><tr><th>CID</th><th>Tipo</th><th>Size</th></tr></thead>
      <tbody>${ipfs.slice(0, 14).map(o => `
        <tr>
          <td class="mono">${esc(o.cid.slice(0, 18))}…</td>
          <td>${esc(o.mimeType)}</td>
          <td>${o.sizeBytes} B</td>
        </tr>`).join("")}
      </tbody>
    </table>
  `;

  $("postgresExplorer").innerHTML = `
    <table class="table">
      <thead><tr><th>EPREL</th><th>Marchio / Modello</th><th>OS</th><th>Energ.</th><th>Rip. UE</th><th>Indice UE (S_DD / S_F / S_T / S_SP / S_SU / S_RI)</th></tr></thead>
      <tbody>${pg.map(r => `
        <tr>
          <td class="mono">${esc(r.numeroRegistrazioneEPREL || "—")}</td>
          <td><strong>${esc(r.marchio || r.marca)}</strong> ${esc(r.identificativoModello || r.modello)}</td>
          <td>${esc(r.sistemaOperativo || "Android")}</td>
          <td><span class="badge badge-green">${esc(r.classeEfficienzaEnergetica || "—")}</span></td>
          <td><span class="badge badge-cyan">${esc(r.classeRiparabilitaUE || "—")}</span></td>
          <td class="mono"><strong>${fmtNumIt(r.indiceUE)}</strong> (${fmtNumIt(r.punteggioProfonditaSmontaggio)} / ${fmtNumIt(r.punteggioElementiFissaggio)} / ${fmtNumIt(r.punteggioTipoAttrezzi)} / ${fmtNumIt(r.punteggioPezziRicambio)} / ${fmtNumIt(r.punteggioAggiornamentiSoftware)} / ${fmtNumIt(r.punteggioInfoRiparazione)})</td>
        </tr>`).join("")}
      </tbody>
    </table>
  `;

  $("notificationsList").innerHTML = notifs.length
    ? notifs.map(n => `
      <div class="notif ${esc(n.livello)}">
        <strong>${esc(n.titolo)}</strong> <span class="badge badge-cyan">${esc(n.destinatario)}</span>
        <div class="muted">${esc(n.messaggio)}</div>
      </div>`).join("")
    : `<div class="muted">Nessuna notifica.</div>`;
}

function renderUsersTable(users) {
  $("usersTableWrap").innerHTML = `
    <table class="table">
      <thead><tr><th>Username</th><th>Ruolo</th><th>Pubkey Solana</th></tr></thead>
      <tbody>${users.map(u => `
        <tr>
          <td><strong>${esc(u.username)}</strong></td>
          <td>${esc(u.ruolo)}</td>
          <td class="mono">${esc(u.publicKeySolana.slice(0, 16))}…</td>
        </tr>`).join("")}
      </tbody>
    </table>
  `;
}

// Event listeners
document.querySelectorAll(".tab").forEach(btn => {
  btn.addEventListener("click", async () => {
    document.querySelectorAll(".tab").forEach(b => b.classList.remove("active"));
    document.querySelectorAll(".tab-panel").forEach(p => p.classList.remove("active"));
    btn.classList.add("active");
    $(`tab-${btn.dataset.tab}`).classList.add("active");
    if (btn.dataset.tab === "explorer" || btn.dataset.tab === "admin") {
      await loadExplorers();
    }
  });
});

$("roleSelect").addEventListener("change", (e) => {
  state.activeUser = e.target.value;
  const current = state.users.find(u => u.username === state.activeUser);
  $("roleBadge").textContent = current ? current.ruolo : "UTENTE";
  showToast(`Ruolo attivo: ${state.activeUser} (${current ? current.ruolo : ""})`);
});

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
$("btnRefresh").addEventListener("click", loadAll);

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
      headers: { "X-Demo-User": "utente" },
      body: JSON.stringify({ qrPayload: $("qrPayload").value, questionario }),
    });
    const box = $("conferisciResult");
    box.classList.remove("hidden");
    box.innerHTML = `<strong>Dispositivo registrato!</strong><br/>Codice univoco da apporre sul pacco: <span class="mono">${esc(dev.codiceUnivoco)}</span><br/>Indirizzo hub: <em>${esc(dev.spedizione.indirizzoAzienda)}</em>`;
    showToast("Dispositivo registrato e DPP salvato su PostgreSQL!");
    await loadAll();
    $("shipDeviceId").value = dev.codiceUnivoco;
  } catch (e) {
    showToast(e.message, true);
  }
});

$("btnSpedisci").addEventListener("click", async () => {
  try {
    const id = $("shipDeviceId").value;
    await api(`/api/devices/${id}/spedizione`, {
      method: "POST",
      headers: { "X-Demo-User": "utente" },
      body: JSON.stringify({ corriere: $("shipCarrier").value, tracking: $("shipTracking").value }),
    });
    showToast("Spedizione registrata! Stato aggiornato a SPEDITO.");
    await loadAll();
  } catch (e) {
    showToast(e.message, true);
  }
});

$("btnRicezione").addEventListener("click", async () => {
  try {
    const id = $("opDeviceId").value;
    await api(`/api/devices/${id}/ricezione`, { method: "POST", headers: { "X-Demo-User": "operatore" } });
    showToast("Pacco preso in carico dall'operatore (IN_VERIFICA).");
    await loadAll();
  } catch (e) {
    showToast(e.message, true);
  }
});

$("btnWiping").addEventListener("click", async () => {
  try {
    const id = $("opDeviceId").value;
    const cert = await api(`/api/devices/${id}/wiping`, {
      method: "POST",
      headers: { "X-Demo-User": "operatore" },
      body: JSON.stringify({
        durataMinuti: Number($("wipeDurata").value),
        badSectors: Number($("wipeBadSectors").value),
        guastoHardware: $("wipeGuasto").checked,
        residuiDati: $("wipeResidui").checked,
      }),
    });
    showToast(`Data Wiping convalidato e notarizzato! CID: ${cert.cidIPFSCertificato.slice(0, 12)}…`);
    await loadAll();
  } catch (e) {
    showToast(e.message, true);
  }
});

$("btnAnalizzaCV").addEventListener("click", async () => {
  try {
    const id = $("opDeviceId").value;
    const hitlOverrides = $("hitlEnable").checked ? { BATTERIA: Number($("hitlBatteria").value) } : {};
    const res = await api(`/api/devices/${id}/cv-analisi`, {
      method: "POST",
      headers: { "X-Demo-User": "operatore" },
      body: JSON.stringify({ preset: $("cvPreset").value, hitlOverrides }),
    });
    const idx = res.indice;
    const dets = res.analisiCV.rilevazioni || [];
    const out = $("cvOutput");
    out.classList.remove("hidden");
    out.innerHTML = `
      <h3>Risultato Analisi CV &amp; Indice di Riparabilità R</h3>
      <div class="meta-grid" style="margin-bottom:10px">
        <div class="meta-box"><span class="meta-k">Indice UE</span><span class="meta-v">${Number(idx.indiceUE).toFixed(2)}</span></div>
        <div class="meta-box"><span class="meta-k">Danno Totale / Salute Residua</span><span class="meta-v">${Number(idx.dannoTotale).toFixed(3)} / ${Number(idx.saluteResidua).toFixed(3)}</span></div>
        <div class="meta-box"><span class="meta-k">Indice R finale</span><span class="meta-v ${idx.valoreR >= 2.6 ? "green" : "amber"}">${Number(idx.valoreR).toFixed(2)} (${esc(idx.classeAssegnata)})</span></div>
        <div class="meta-box"><span class="meta-k">Percorso instradato</span><span class="meta-v">${esc(idx.percorso)}</span></div>
      </div>
      ${idx.regolaCriticaSchedaMadreAttivata ? `<div class="verify-box verify-fail"><strong>Regola critica Scheda Madre attivata</strong>: gravità ≥ 0.80 ⇒ Indice R impostato direttamente a 1.00 (Classe E, Loop B).</div>` : ""}
      <div class="img-grid">
        ${dets.map(d => `
          <div class="img-card">
            <img src="/api/devices/${id}/image/${d.componente}?t=${Date.now()}" alt="${esc(d.componente)}" />
            <div class="cap">
              <strong>${esc(d.componente)}</strong><br/>
              ${esc(d.tipoDifetto)} · g=${Number(d.gravita).toFixed(2)} · conf=${Number(d.confidenza).toFixed(2)}
              ${d.hitlModificato ? `<span class="badge badge-amber">HITL</span>` : ""}
            </div>
          </div>`).join("")}
      </div>
    `;
    showToast(`Analisi CV completata: ${idx.classeAssegnata} → ${idx.percorso}`);
    await loadAll();
  } catch (e) {
    showToast(e.message, true);
  }
});

$("btnUpdateRole").addEventListener("click", async () => {
  try {
    await api("/api/admin/roles", {
      method: "POST",
      headers: { "X-Demo-User": "admin" },
      body: JSON.stringify({ username: $("adminUserSelect").value, ruolo: $("adminRoleSelect").value }),
    });
    showToast("Ruolo aggiornato on-chain con firma Ed25519!");
    await loadAll();
    await loadExplorers();
  } catch (e) {
    showToast(e.message, true);
  }
});

loadAll().catch(e => showToast("Errore caricamento iniziale: " + e.message, true));
