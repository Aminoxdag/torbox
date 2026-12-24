"use strict";

const API_BASE = "https://torbox-api.aminox-dag.workers.dev/v1/api";
const VAULT_KEY = "torbox-vault-v1";
const POSITIONS_KEY = "torbox-positions-v1";
const VIDEO_EXTENSIONS = new Set(["mp4", "mkv", "avi", "mov", "webm", "m4v", "ts", "wmv", "flv", "mpg", "mpeg"]);
const encoder = new TextEncoder();
const decoder = new TextDecoder();

const $ = (id) => document.getElementById(id);
const els = {
  authView: $("authView"), appView: $("appView"), setupForm: $("setupForm"), unlockForm: $("unlockForm"),
  apiKeyInput: $("apiKeyInput"), setupPassword: $("setupPassword"), setupPassword2: $("setupPassword2"),
  unlockPassword: $("unlockPassword"), authError: $("authError"), demoButton: $("demoButton"),
  stats: $("stats"), searchInput: $("searchInput"), sortSelect: $("sortSelect"), filterChips: $("filterChips"),
  refreshButton: $("refreshButton"), lockButton: $("lockButton"), toggleAdd: $("toggleAdd"), addForm: $("addForm"),
  addInput: $("addInput"), queueInput: $("queueInput"), appError: $("appError"), loading: $("loading"),
  emptyState: $("emptyState"), library: $("library"), forgetButton: $("forgetButton"), forgetFromAuth: $("forgetFromAuth"),
  playerOverlay: $("playerOverlay"), playerTitle: $("playerTitle"), videoPlayer: $("videoPlayer"),
  playerError: $("playerError"), closePlayer: $("closePlayer"), externalPlayer: $("externalPlayer"), toast: $("toast")
};

let apiKey = null;
let demoMode = false;
let entries = [];
let activeFilter = "all";
let currentEntry = null;
let currentStreamUrl = null;
let lockTimer = null;
let toastTimer = null;
let lastPositionSave = 0;

function bytesToBase64(bytes) {
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary);
}
function base64ToBytes(value) {
  const binary = atob(value);
  return Uint8Array.from(binary, (char) => char.charCodeAt(0));
}
async function deriveKey(password, salt, iterations) {
  const material = await crypto.subtle.importKey("raw", encoder.encode(password), "PBKDF2", false, ["deriveKey"]);
  return crypto.subtle.deriveKey(
    { name: "PBKDF2", salt, iterations, hash: "SHA-256" },
    material,
    { name: "AES-GCM", length: 256 },
    false,
    ["encrypt", "decrypt"]
  );
}
async function saveVault(key, password) {
  const iterations = 600000;
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const cryptoKey = await deriveKey(password, salt, iterations);
  const encrypted = await crypto.subtle.encrypt({ name: "AES-GCM", iv }, cryptoKey, encoder.encode(key));
  localStorage.setItem(VAULT_KEY, JSON.stringify({
    v: 1,
    iterations,
    salt: bytesToBase64(salt),
    iv: bytesToBase64(iv),
    data: bytesToBase64(new Uint8Array(encrypted))
  }));
}
async function unlockVault(password) {
  const raw = localStorage.getItem(VAULT_KEY);
  if (!raw) throw new Error("لا يوجد مفتاح محفوظ في هذا الجهاز.");
  const vault = JSON.parse(raw);
  const cryptoKey = await deriveKey(password, base64ToBytes(vault.salt), vault.iterations);
  try {
    const decrypted = await crypto.subtle.decrypt(
      { name: "AES-GCM", iv: base64ToBytes(vault.iv) },
      cryptoKey,
      base64ToBytes(vault.data)
    );
    return decoder.decode(decrypted);
  } catch {
    throw new Error("كلمة المرور غير صحيحة.");
  }
}

async function api(path, options = {}, keyOverride = apiKey) {
  if (demoMode) return demoApi(path, options);
  if (!keyOverride) throw new Error("الموقع مقفل.");
  const headers = new Headers(options.headers || {});
  headers.set("Authorization", `Bearer ${keyOverride}`);
  headers.set("Accept", "application/json");
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
    credentials: "omit",
    cache: "no-store",
    referrerPolicy: "no-referrer"
  });
  let payload = null;
  try { payload = await response.json(); } catch { /* handled below */ }
  if (!response.ok || payload?.success === false) {
    const detail = payload?.detail || payload?.error || `خطأ من TorBox (${response.status})`;
    throw new Error(String(detail));
  }
  return payload?.data;
}

async function validateKey(key) {
  await api("/user/me?settings=false", {}, key);
}

async function fetchAll(type, bypassCache) {
  const all = [];
  const limit = 1000;
  for (let offset = 0; ; offset += limit) {
    const params = new URLSearchParams({ offset: String(offset), limit: String(limit) });
    if (bypassCache) params.set("bypass_cache", "true");
    const data = await api(`/${type}/mylist?${params}`);
    const page = Array.isArray(data) ? data : (data ? [data] : []);
    all.push(...page);
    if (page.length < limit) break;
  }
  return all;
}

function isVideoFile(file) {
  const name = String(file?.short_name || file?.name || "");
  const ext = name.split(".").pop()?.toLowerCase();
  return VIDEO_EXTENSIONS.has(ext) || String(file?.mimetype || "").startsWith("video/");
}
function cleanName(name) {
  return String(name || "بدون اسم").split("/").pop().replace(/[._]+/g, " ").trim();
}
function progressValue(item) {
  const raw = Number(item?.progress || 0);
  if (!Number.isFinite(raw)) return 0;
  return Math.max(0, Math.min(1, raw > 1 ? raw / 100 : raw));
}
function normalize(type, items) {
  const output = [];
  for (const item of items) {
    const files = Array.isArray(item.files) ? item.files.filter(isVideoFile) : [];
    const ready = Boolean(item.download_finished && item.download_present !== false);
    const base = {
      type,
      itemId: item.id,
      itemName: item.name || "بدون اسم",
      ready,
      airlocked: Boolean(item.airlocked),
      state: String(item.download_state || (ready ? "completed" : "downloading")),
      progress: progressValue(item),
      createdAt: Date.parse(item.created_at || item.updated_at || "") || 0
    };
    if (files.length) {
      for (const file of files) {
        output.push({
          ...base,
          fileId: file.id,
          title: cleanName(file.short_name || file.name || item.name),
          rawName: file.name || file.short_name || item.name,
          size: Number(file.size || 0)
        });
      }
    } else {
      output.push({
        ...base,
        fileId: null,
        title: cleanName(item.name),
        rawName: item.name,
        size: Number(item.size || 0)
      });
    }
  }
  return output;
}

function formatSize(bytes) {
  if (!bytes) return "الحجم غير معروف";
  const units = ["B", "KB", "MB", "GB", "TB"];
  let value = bytes;
  let unit = 0;
  while (value >= 1024 && unit < units.length - 1) { value /= 1024; unit++; }
  return `${value >= 10 ? value.toFixed(0) : value.toFixed(1)} ${units[unit]}`;
}
function stateLabel(entry) {
  if (entry.ready && entry.fileId !== null) return "جاهز";
  const labels = {
    downloading: "يُحمّل", uploading: "يرفع", stalled: "متوقف مؤقتًا", paused: "موقوف",
    completed: "مكتمل", cached: "في الكاش", metaDL: "يجلب البيانات", checkingResumeData: "يفحص",
    queued: "في الانتظار", failed: "فشل", error: "خطأ", missingFiles: "ملفات مفقودة"
  };
  return labels[entry.state] || entry.state;
}
function qualityLabel(name) {
  const text = String(name || "").toLowerCase();
  if (/(2160p|4k|uhd)/.test(text)) return "4K";
  if (text.includes("1080p")) return "1080p";
  if (text.includes("720p")) return "720p";
  if (text.includes("480p")) return "480p";
  return null;
}
function showToast(message) {
  els.toast.textContent = message;
  els.toast.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { els.toast.hidden = true; }, 3200);
}
function setBusy(button, busy, busyText) {
  if (!button.dataset.label) button.dataset.label = button.textContent;
  button.disabled = busy;
  button.textContent = busy ? busyText : button.dataset.label;
}

function filteredEntries() {
  const query = els.searchInput.value.trim().toLowerCase();
  let list = entries.filter((entry) => {
    if (query && !`${entry.title} ${entry.itemName} ${entry.rawName}`.toLowerCase().includes(query)) return false;
    if (activeFilter === "ready") return entry.ready && entry.fileId !== null;
    if (activeFilter === "downloading") return !entry.ready;
    if (activeFilter === "torrent") return entry.type === "torrents";
    if (activeFilter === "webdl") return entry.type === "webdl";
    if (activeFilter === "airlocked") return entry.airlocked;
    return true;
  });
  const sort = els.sortSelect.value;
  list = [...list].sort((a, b) => {
    if (sort === "size") return b.size - a.size;
    if (sort === "name") return a.title.localeCompare(b.title, "ar");
    return b.createdAt - a.createdAt || b.itemId - a.itemId;
  });
  return list;
}

function badge(text, className = "") {
  const span = document.createElement("span");
  span.className = `badge ${className}`.trim();
  span.textContent = text;
  return span;
}
function render() {
  const list = filteredEntries();
  const readyCount = entries.filter((e) => e.ready && e.fileId !== null).length;
  const totalSize = entries.reduce((sum, e) => sum + e.size, 0);
  els.stats.textContent = `${entries.length} فيديو/تنزيل • ${readyCount} جاهز • ${formatSize(totalSize)}`;
  els.library.replaceChildren();
  els.emptyState.hidden = list.length !== 0;
  if (!list.length) {
    els.emptyState.textContent = entries.length
      ? "لا توجد نتائج مطابقة للبحث أو التصفية."
      : "مكتبة TorBox فارغة حاليًا. أضف Magnet أو رابطًا من الزر أعلاه.";
  }

  for (const entry of list) {
    const card = document.createElement("article");
    card.className = "card";

    const play = document.createElement("button");
    play.type = "button";
    play.className = "play-button";
    play.textContent = "▶";
    play.disabled = !entry.ready || entry.fileId === null;
    play.setAttribute("aria-label", `تشغيل ${entry.title}`);
    play.addEventListener("click", () => openPlayer(entry));

    const main = document.createElement("div");
    main.className = "card-main";
    const title = document.createElement("h2");
    title.className = "card-title";
    title.textContent = entry.title;
    title.title = entry.rawName || entry.title;

    const meta = document.createElement("div");
    meta.className = "meta";
    meta.append(
      badge(stateLabel(entry), entry.ready ? "ready" : ""),
      badge(entry.type === "torrents" ? "تورنت" : "رابط ويب"),
      badge(formatSize(entry.size))
    );
    const quality = qualityLabel(entry.rawName);
    if (quality) meta.append(badge(quality));
    if (entry.airlocked) meta.append(badge("AirLock 🔒", "airlock"));

    main.append(title, meta);

    if (!entry.ready) {
      const progress = document.createElement("div");
      progress.className = "progress";
      const bar = document.createElement("span");
      bar.style.width = `${Math.round(entry.progress * 100)}%`;
      progress.append(bar);
      main.append(progress);
    }

    const actions = document.createElement("div");
    actions.className = "card-actions";
    const external = document.createElement("button");
    external.type = "button";
    external.className = "small-button";
    external.textContent = "فتح خارجي";
    external.disabled = !entry.ready || entry.fileId === null;
    external.addEventListener("click", () => openExternal(entry, external));
    const airlock = document.createElement("button");
    airlock.type = "button";
    airlock.className = "small-button";
    airlock.textContent = entry.airlocked ? "إلغاء AirLock" : "حفظ AirLock";
    airlock.addEventListener("click", () => toggleAirlock(entry, airlock));
    actions.append(external, airlock);
    main.append(actions);

    card.append(play, main);
    els.library.append(card);
  }
}

async function loadLibrary(bypassCache = false) {
  els.loading.hidden = false;
  els.appError.textContent = "";
  els.refreshButton.disabled = true;
  try {
    const [torrents, webDownloads] = await Promise.all([
      fetchAll("torrents", bypassCache),
      fetchAll("webdl", bypassCache)
    ]);
    entries = [...normalize("torrents", torrents), ...normalize("webdl", webDownloads)];
    render();
  } catch (error) {
    els.appError.textContent = `تعذر جلب المكتبة: ${error.message}`;
    if (!entries.length) render();
  } finally {
    els.loading.hidden = true;
    els.refreshButton.disabled = false;
  }
}

async function streamUrl(entry) {
  if (demoMode) return "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4";
  const params = new URLSearchParams({
    token: apiKey,
    file_id: String(entry.fileId),
    zip_link: "false",
    redirect: "false"
  });
  params.set(entry.type === "torrents" ? "torrent_id" : "web_id", String(entry.itemId));
  const data = await api(`/${entry.type}/requestdl?${params}`);
  const url = typeof data === "string" ? data : data?.url || data?.link;
  if (!url || !/^https:\/\//.test(url)) throw new Error("لم يرجع TorBox رابط تشغيل صالحًا.");
  return url;
}

function positions() {
  try { return JSON.parse(localStorage.getItem(POSITIONS_KEY) || "{}"); } catch { return {}; }
}
function entryPositionId(entry) {
  return `${entry.type}:${entry.itemId}:${entry.fileId}`;
}
async function openPlayer(entry) {
  currentEntry = entry;
  currentStreamUrl = null;
  els.playerTitle.textContent = entry.title;
  els.playerError.textContent = "جارٍ تجهيز التشغيل…";
  els.playerOverlay.hidden = false;
  els.videoPlayer.removeAttribute("src");
  els.videoPlayer.load();
  try {
    currentStreamUrl = await streamUrl(entry);
    els.videoPlayer.src = currentStreamUrl;
    els.playerError.textContent = "";
    await els.videoPlayer.play().catch(() => {});
  } catch (error) {
    els.playerError.textContent = `تعذر التشغيل: ${error.message}`;
  }
}
async function openExternal(entry, button) {
  const popup = window.open("about:blank", "_blank");
  if (popup) popup.opener = null;
  setBusy(button, true, "جارٍ التجهيز…");
  try {
    const url = await streamUrl(entry);
    if (popup) popup.location.href = url;
    else window.location.href = url;
  } catch (error) {
    if (popup) popup.close();
    showToast(`تعذر فتح الرابط: ${error.message}`);
  } finally {
    setBusy(button, false);
  }
}
function closePlayer() {
  savePosition(true);
  els.videoPlayer.pause();
  els.videoPlayer.removeAttribute("src");
  els.videoPlayer.load();
  els.playerOverlay.hidden = true;
  currentEntry = null;
  currentStreamUrl = null;
}
function savePosition(force = false) {
  if (!currentEntry || !Number.isFinite(els.videoPlayer.currentTime)) return;
  const now = Date.now();
  if (!force && now - lastPositionSave < 5000) return;
  lastPositionSave = now;
  const all = positions();
  const id = entryPositionId(currentEntry);
  if (els.videoPlayer.currentTime > 10) all[id] = Math.floor(els.videoPlayer.currentTime);
  else delete all[id];
  localStorage.setItem(POSITIONS_KEY, JSON.stringify(all));
}

async function toggleAirlock(entry, button) {
  setBusy(button, true, "جارٍ الحفظ…");
  try {
    if (!demoMode) {
      const isTorrent = entry.type === "torrents";
      await api(isTorrent ? "/torrents/edittorrent" : "/webdl/editwebdownload", {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(isTorrent
          ? { torrent_id: entry.itemId, airlocked: !entry.airlocked }
          : { webdl_id: entry.itemId, airlocked: !entry.airlocked })
      });
    }
    const next = !entry.airlocked;
    for (const other of entries) {
      if (other.type === entry.type && other.itemId === entry.itemId) other.airlocked = next;
    }
    render();
    showToast(next ? "تم حفظه في AirLock" : "تم إلغاء AirLock");
  } catch (error) {
    showToast(`تعذر تعديل AirLock: ${error.message}`);
    setBusy(button, false);
  }
}

function showApp() {
  els.authView.hidden = true;
  els.appView.hidden = false;
  resetLockTimer();
}
function lock(message = "") {
  closePlayer();
  apiKey = null;
  demoMode = false;
  entries = [];
  els.library.replaceChildren();
  els.appView.hidden = true;
  els.authView.hidden = false;
  els.unlockPassword.value = "";
  els.authError.textContent = message;
  refreshAuthForms();
  clearTimeout(lockTimer);
}
function refreshAuthForms() {
  const hasVault = Boolean(localStorage.getItem(VAULT_KEY));
  els.setupForm.hidden = hasVault;
  els.unlockForm.hidden = !hasVault;
  els.setupForm.classList.toggle("is-hidden", hasVault);
  els.unlockForm.classList.toggle("is-hidden", !hasVault);
}
function resetLockTimer() {
  clearTimeout(lockTimer);
  if (!apiKey && !demoMode) return;
  lockTimer = setTimeout(() => {
    if (!els.videoPlayer.paused && !els.playerOverlay.hidden) {
      resetLockTimer();
      return;
    }
    lock("تم قفل الموقع تلقائيًا لحماية مفتاحك.");
  }, 30 * 60 * 1000);
}

els.setupForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  els.authError.textContent = "";
  const key = els.apiKeyInput.value.trim();
  const password = els.setupPassword.value;
  if (password !== els.setupPassword2.value) {
    els.authError.textContent = "كلمتا المرور غير متطابقتين.";
    return;
  }
  const button = els.setupForm.querySelector("button[type=submit]");
  setBusy(button, true, "جارٍ التحقق والتشفير…");
  try {
    await validateKey(key);
    await saveVault(key, password);
    apiKey = key;
    els.apiKeyInput.value = "";
    els.setupPassword.value = "";
    els.setupPassword2.value = "";
    showApp();
    await loadLibrary(false);
  } catch (error) {
    els.authError.textContent = `لم يتم الحفظ: ${error.message}`;
  } finally {
    setBusy(button, false);
  }
});

els.unlockForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  els.authError.textContent = "";
  const button = els.unlockForm.querySelector("button[type=submit]");
  setBusy(button, true, "جارٍ فتح القفل…");
  try {
    const key = await unlockVault(els.unlockPassword.value);
    await validateKey(key);
    apiKey = key;
    els.unlockPassword.value = "";
    showApp();
    await loadLibrary(false);
  } catch (error) {
    els.authError.textContent = error.message;
  } finally {
    setBusy(button, false);
  }
});

function forgetKey() {
  if (!confirm("سيُحذف مفتاح TorBox المشفّر من هذا الجهاز فقط. هل تريد المتابعة؟")) return;
  localStorage.removeItem(VAULT_KEY);
  localStorage.removeItem(POSITIONS_KEY);
  lock("تم حذف المفتاح من هذا الجهاز.");
}
els.forgetButton.addEventListener("click", forgetKey);
els.forgetFromAuth.addEventListener("click", forgetKey);
els.lockButton.addEventListener("click", () => lock());
els.refreshButton.addEventListener("click", () => loadLibrary(true));
els.searchInput.addEventListener("input", render);
els.sortSelect.addEventListener("change", render);
els.filterChips.addEventListener("click", (event) => {
  const button = event.target.closest("[data-filter]");
  if (!button) return;
  activeFilter = button.dataset.filter;
  for (const chip of els.filterChips.querySelectorAll(".chip")) chip.classList.toggle("active", chip === button);
  render();
});
els.toggleAdd.addEventListener("click", () => {
  els.addForm.hidden = !els.addForm.hidden;
  if (!els.addForm.hidden) els.addInput.focus();
});
els.addForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  const value = els.addInput.value.trim();
  const button = els.addForm.querySelector("button[type=submit]");
  setBusy(button, true, "جارٍ الإضافة…");
  els.appError.textContent = "";
  try {
    if (demoMode) {
      showToast("النسخة التجريبية لا تضيف تنزيلات حقيقية.");
      return;
    }
    const form = new FormData();
    form.set("as_queued", els.queueInput.checked ? "true" : "false");
    if (value.toLowerCase().startsWith("magnet:")) {
      form.set("magnet", value);
      await api("/torrents/createtorrent", { method: "POST", body: form });
    } else if (/^https?:\/\//i.test(value)) {
      form.set("link", value);
      await api("/webdl/createwebdownload", { method: "POST", body: form });
    } else {
      throw new Error("أدخل Magnet أو رابط http/https صحيحًا.");
    }
    els.addInput.value = "";
    els.addForm.hidden = true;
    showToast("تمت الإضافة إلى TorBox");
    await loadLibrary(true);
  } catch (error) {
    els.appError.textContent = `تعذرت الإضافة: ${error.message}`;
  } finally {
    setBusy(button, false);
  }
});

els.closePlayer.addEventListener("click", closePlayer);
els.playerOverlay.addEventListener("click", (event) => {
  if (event.target === els.playerOverlay) closePlayer();
});
els.externalPlayer.addEventListener("click", async () => {
  if (!currentEntry) return;
  const popup = window.open("about:blank", "_blank");
  if (popup) popup.opener = null;
  try {
    const url = currentStreamUrl || await streamUrl(currentEntry);
    if (popup) popup.location.href = url;
    else window.location.href = url;
  } catch (error) {
    if (popup) popup.close();
    els.playerError.textContent = `تعذر فتح المشغّل الخارجي: ${error.message}`;
  }
});
els.videoPlayer.addEventListener("loadedmetadata", () => {
  if (!currentEntry) return;
  const saved = Number(positions()[entryPositionId(currentEntry)] || 0);
  if (saved > 10 && saved < els.videoPlayer.duration - 10) els.videoPlayer.currentTime = saved;
});
els.videoPlayer.addEventListener("timeupdate", () => savePosition(false));
els.videoPlayer.addEventListener("pause", () => savePosition(true));
els.videoPlayer.addEventListener("ended", () => {
  if (!currentEntry) return;
  const all = positions();
  delete all[entryPositionId(currentEntry)];
  localStorage.setItem(POSITIONS_KEY, JSON.stringify(all));
});
els.videoPlayer.addEventListener("error", () => {
  if (!els.playerOverlay.hidden) {
    els.playerError.textContent = "المتصفح لم يستطع تشغيل صيغة هذا الملف. جرّب «فتح في مشغّل خارجي».";
  }
});
for (const eventName of ["pointerdown", "keydown", "touchstart"]) {
  document.addEventListener(eventName, resetLockTimer, { passive: true });
}
document.addEventListener("keydown", (event) => {
  if (event.key === "Escape" && !els.playerOverlay.hidden) closePlayer();
});

/* Local-only demo data for layout testing. It is disabled on GitHub Pages. */
function demoApi(path) {
  if (path.startsWith("/user/me")) return Promise.resolve({ plan: 1 });
  if (path.startsWith("/torrents/mylist")) return Promise.resolve([
    { id: 1, name: "Example.Movie.2026.1080p", download_finished: true, download_present: true, download_state: "completed", airlocked: true, created_at: "2026-12-24T00:00:00Z", files: [{ id: 10, name: "Example.Movie.2026.1080p.mp4", short_name: "Example.Movie.2026.1080p.mp4", size: 2400000000, mimetype: "video/mp4" }] },
    { id: 2, name: "Another.Film.2160p", download_finished: false, download_present: true, download_state: "downloading", progress: 0.64, created_at: "2026-12-23T00:00:00Z", size: 9000000000, files: [] }
  ]);
  if (path.startsWith("/webdl/mylist")) return Promise.resolve([
    { id: 3, name: "Web.Download.720p", download_finished: true, download_present: true, download_state: "completed", airlocked: false, created_at: "2026-12-22T00:00:00Z", files: [{ id: 30, name: "Web.Download.720p.mkv", short_name: "Web.Download.720p.mkv", size: 900000000, mimetype: "video/x-matroska" }] }
  ]);
  return Promise.resolve({});
}
if (["localhost", "127.0.0.1"].includes(location.hostname)) {
  els.demoButton.hidden = false;
  els.demoButton.addEventListener("click", async () => {
    demoMode = true;
    apiKey = "demo";
    showApp();
    await loadLibrary(false);
  });
}

refreshAuthForms();
