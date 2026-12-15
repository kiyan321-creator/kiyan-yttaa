(function () {
  const STORAGE_KEYS = {
    FAVORITES: "ky_favorites_v2",
    HISTORY: "ky_history_v1",
    DOWNLOADS: "ky_downloads_v1"
  };

  const DEFAULT_FAVORITES = [
    { title: "Menu Game", url: "https://kiyan321-creator.github.io/yttaa/" },
    { title: "Animasu", url: "https://animasu.me/" },
    { title: "SSSTik", url: "https://ssstik.io/id" },
    { title: "SaveFrom", url: "https://savefrom.co.id/youtube-video-downloader" },
    { title: "Vookmail", url: "https://www.vookmail.com/temporary-email-generator" }
  ];

  const els = {
    currentPageLabel: document.getElementById("current-page-label"),
    btnBack: document.getElementById("btn-back"),
    btnForward: document.getElementById("btn-forward"),
    btnReload: document.getElementById("btn-reload"),
    btnFav: document.getElementById("btn-fav"),
    btnTabs: document.getElementById("btn-tabs"),
    btnHome: document.getElementById("btn-home"),
    homeUrlForm: document.getElementById("home-url-form"),
    homeUrlInput: document.getElementById("home-url-input"),
    homeDashboard: document.getElementById("home-dashboard"),
    webFrame: document.getElementById("web-frame"),
    downloadList: document.getElementById("download-list"),
    favoritesList: document.getElementById("favorites-list"),
    historyList: document.getElementById("history-list"),
    btnClearDownloads: document.getElementById("btn-clear-downloads"),
    btnClearHistory: document.getElementById("btn-clear-history"),
    dlBadge: document.getElementById("dl-badge"),
    miniDlBanner: document.getElementById("mini-dl-banner"),
    miniDlTitle: document.getElementById("mini-dl-title"),
    miniDlSub: document.getElementById("mini-dl-sub"),
    btnJumpDownloads: document.getElementById("btn-jump-downloads"),
    appShell: document.getElementById("app-shell"),
    previewTopBar: document.getElementById("preview-top-bar"),
    btnPreviewMenu: document.getElementById("btn-preview-menu"),
    previewMenuDropdown: document.getElementById("preview-menu-dropdown")
  };

  let state = {
    currentUrl: "",
    currentTitle: "Beranda",
    navHistory: [],
    navIndex: -1,
    favorites: loadJson(STORAGE_KEYS.FAVORITES, DEFAULT_FAVORITES),
    visitHistory: loadJson(STORAGE_KEYS.HISTORY, []),
    downloads: loadJson(STORAGE_KEYS.DOWNLOADS, [])
  };

  const fallbackTimers = {};

  function hasNativeWebView() {
    return Boolean(window.AndroidBridge && typeof window.AndroidBridge.openUrlInWebView === "function");
  }

  function loadJson(key, fallback) {
    try {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : fallback;
    } catch (_) {
      return fallback;
    }
  }

  function saveJson(key, val) {
    try {
      localStorage.setItem(key, JSON.stringify(val));
    } catch (_) {}
  }

  function formatBytes(bytes) {
    if (!bytes || bytes <= 0) return "0 B";
    const units = ["B", "KB", "MB", "GB"];
    const i = Math.min(units.length - 1, Math.floor(Math.log(bytes) / Math.log(1024)));
    return (bytes / Math.pow(1024, i)).toFixed(i === 0 ? 0 : 1) + " " + units[i];
  }

  function guessMediaName(url, customName) {
    let name = (customName || "").trim();
    if (!name) {
      try {
        const cleanPath = (url || "").split("?")[0].split("#")[0];
        const rawPart = decodeURIComponent(cleanPath.split("/").pop() || "");
        name = rawPart || "file_unduhan";
      } catch (_) {
        name = "file_unduhan";
      }
    }

    const lowerUrl = (url || "").toLowerCase();
    let ext = null;
    if (lowerUrl.includes(".mp4")) ext = ".mp4";
    else if (lowerUrl.includes(".mp3")) ext = ".mp3";
    else if (lowerUrl.includes(".webm")) ext = ".webm";
    else if (lowerUrl.includes(".m4a")) ext = ".m4a";
    else if (lowerUrl.includes(".jpg") || lowerUrl.includes(".jpeg")) ext = ".jpg";
    else if (lowerUrl.includes(".png")) ext = ".png";
    else if (lowerUrl.includes(".zip")) ext = ".zip";

    const lowerName = name.toLowerCase();
    const hasExt = /\.(mp4|mp3|webm|m4a|mkv|jpg|jpeg|png|webp|gif|zip|rar|pdf|apk)$/i.test(lowerName);
    if (lowerName.endsWith(".bin")) {
      name = name.slice(0, -4) + (ext || ".mp4");
    } else if (!hasExt && ext) {
      name = name + ext;
    }
    return name;
  }

  function normalizeUrl(input) {
    const trimmed = (input || "").trim();
    if (!trimmed) return "";
    if (/^https?:\/\//i.test(trimmed)) return trimmed;
    if (trimmed.includes(".") && !trimmed.includes(" ")) {
      return "https://" + trimmed;
    }
    return "https://www.google.com/search?q=" + encodeURIComponent(trimmed);
  }

  function switchTab(tabName) {
    document.querySelectorAll(".tab-panel").forEach((panel) => {
      panel.classList.toggle("active", panel.id === "panel-" + tabName);
    });
    document.querySelectorAll(".nav-btn").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.tab === tabName);
    });
  }

  function openUrl(rawUrl, recordNav = true) {
    const target = normalizeUrl(rawUrl);
    if (!target) return;

    state.currentUrl = target;
    try {
      state.currentTitle = new URL(target).hostname.replace(/^www\./, "");
    } catch (_) {
      state.currentTitle = target;
    }

    if (recordNav) {
      state.navHistory = state.navHistory.slice(0, state.navIndex + 1);
      state.navHistory.push(target);
      state.navIndex = state.navHistory.length - 1;
    }

    els.currentPageLabel.textContent = state.currentTitle + " • " + target;
    addVisitHistory(state.currentTitle, target);
    updateFavIcon();
    highlightChip(target);

    if (hasNativeWebView()) {
      setWebPreviewMode(false);
      els.webFrame.style.display = "none";
      els.webFrame.src = "about:blank";
      els.homeDashboard.style.display = "flex";
      window.AndroidBridge.openUrlInWebView(target);
    } else {
      setWebPreviewMode(true);
      els.homeDashboard.style.display = "none";
      els.webFrame.style.display = "block";
      els.webFrame.src = target;
    }
  }

  function setWebPreviewMode(enabled) {
    if (els.appShell) {
      els.appShell.classList.toggle("web-preview-mode", enabled);
    }
    if (els.previewTopBar) {
      els.previewTopBar.style.display = enabled ? "flex" : "none";
    }
    if (els.previewMenuDropdown && !enabled) {
      els.previewMenuDropdown.style.display = "none";
    }
  }

  function showHome() {
    setWebPreviewMode(false);
    state.currentUrl = "";
    state.currentTitle = "Beranda";
    els.currentPageLabel.textContent = "Beranda • Anime Glass Hub";
    els.webFrame.style.display = "none";
    els.webFrame.src = "about:blank";
    els.homeDashboard.style.display = "flex";
    updateFavIcon();
    highlightChip("");
  }

  function highlightChip(url) {
    document.querySelectorAll(".chip[data-url]").forEach((chip) => {
      const chipUrl = chip.dataset.url;
      chip.classList.toggle("active-chip", Boolean(url && url.startsWith(chipUrl)));
    });
  }

  function addVisitHistory(title, url) {
    const filtered = state.visitHistory.filter((item) => item.url !== url);
    filtered.unshift({
      title: title || url,
      url,
      time: new Date().toLocaleTimeString("id-ID", { hour: "2-digit", minute: "2-digit" })
    });
    state.visitHistory = filtered.slice(0, 40);
    saveJson(STORAGE_KEYS.HISTORY, state.visitHistory);
    renderLibrary();
  }

  function isFavorited(url) {
    return state.favorites.some((f) => f.url === url);
  }

  function updateFavIcon() {
    if (!state.currentUrl) {
      els.btnFav.textContent = "☆";
      return;
    }
    els.btnFav.textContent = isFavorited(state.currentUrl) ? "★" : "☆";
  }

  function toggleFavorite() {
    if (!state.currentUrl) return;
    if (isFavorited(state.currentUrl)) {
      state.favorites = state.favorites.filter((f) => f.url !== state.currentUrl);
    } else {
      state.favorites.unshift({
        title: state.currentTitle || state.currentUrl,
        url: state.currentUrl
      });
    }
    saveJson(STORAGE_KEYS.FAVORITES, state.favorites);
    updateFavIcon();
    renderLibrary();
  }

  function renderLibrary() {
    if (!state.favorites.length) {
      els.favoritesList.innerHTML = '<div class="empty-state">Belum ada halaman favorit.</div>';
    } else {
      els.favoritesList.innerHTML = state.favorites
        .map(
          (fav) => `
          <div class="item-card">
            <div class="item-top">
              <div class="item-title">${escapeHtml(fav.title)}</div>
              <span class="status-pill st-completed">FAV</span>
            </div>
            <div class="item-meta"><span>${escapeHtml(fav.url)}</span></div>
            <div class="item-actions">
              <button class="btn-mini" data-open-url="${escapeAttr(fav.url)}">Buka</button>
              <button class="btn-ghost" data-remove-fav="${escapeAttr(fav.url)}">Hapus</button>
            </div>
          </div>`
        )
        .join("");
    }

    if (!state.visitHistory.length) {
      els.historyList.innerHTML = '<div class="empty-state">Riwayat kunjungan masih kosong.</div>';
    } else {
      els.historyList.innerHTML = state.visitHistory
        .map(
          (h) => `
          <div class="item-card">
            <div class="item-top">
              <div class="item-title">${escapeHtml(h.title)}</div>
              <span class="muted">${escapeHtml(h.time || "")}</span>
            </div>
            <div class="item-meta"><span>${escapeHtml(h.url)}</span></div>
            <div class="item-actions">
              <button class="btn-mini" data-open-url="${escapeAttr(h.url)}">Buka Lagi</button>
            </div>
          </div>`
        )
        .join("");
    }
  }

  function upsertDownloadItem(payload) {
    const id = String(payload.id || Date.now());
    const idx = state.downloads.findIndex((d) => String(d.id) === id);
    const prev = idx >= 0 ? state.downloads[idx] : {};

    if (payload.status === "cancelled" && !payload.fileName && prev.fileName) {
      payload.fileName = prev.fileName;
      payload.url = prev.url;
    }

    const record = {
      id,
      fileName: payload.fileName || prev.fileName || "file_unduhan.mp4",
      url: payload.url || prev.url || "",
      progress: typeof payload.progress === "number" ? payload.progress : (prev.progress || 0),
      downloadedBytes:
        typeof payload.downloadedBytes === "number" ? payload.downloadedBytes : (prev.downloadedBytes || 0),
      totalBytes:
        typeof payload.totalBytes === "number" ? payload.totalBytes : (prev.totalBytes || 0),
      status: payload.status || prev.status || "downloading",
      updatedAt: new Date().toLocaleTimeString("id-ID", {
        hour: "2-digit",
        minute: "2-digit",
        second: "2-digit"
      })
    };

    if (idx >= 0) {
      state.downloads[idx] = record;
    } else {
      state.downloads.unshift(record);
    }

    state.downloads = state.downloads.slice(0, 50);
    saveJson(STORAGE_KEYS.DOWNLOADS, state.downloads);
    renderDownloads();
  }

  function cancelDownload(id) {
    const key = String(id);
    if (fallbackTimers[key]) {
      clearInterval(fallbackTimers[key]);
      delete fallbackTimers[key];
    }

    if (window.AndroidBridge && typeof window.AndroidBridge.cancelDownloadFromWeb === "function") {
      window.AndroidBridge.cancelDownloadFromWeb(key);
    } else {
      upsertDownloadItem({ id: key, status: "cancelled" });
    }
  }

  function statusLabel(status) {
    switch (status) {
      case "completed":
        return "Selesai";
      case "cancelled":
        return "Dibatalkan";
      case "failed":
        return "Gagal";
      case "paused":
        return "Jeda";
      default:
        return "Mengunduh";
    }
  }

  function statusClass(status) {
    switch (status) {
      case "completed":
        return "st-completed";
      case "cancelled":
      case "failed":
      case "paused":
        return "st-failed";
      default:
        return "st-downloading";
    }
  }

  function renderDownloads() {
    const activeItems = state.downloads.filter((d) => d.status === "downloading");
    if (activeItems.length > 0) {
      els.dlBadge.style.display = "grid";
      els.dlBadge.textContent = String(activeItems.length);

      const top = activeItems[0];
      els.miniDlBanner.style.display = "flex";
      els.miniDlTitle.textContent = top.fileName;
      els.miniDlSub.textContent =
        top.progress +
        "% • " +
        formatBytes(top.downloadedBytes) +
        (top.totalBytes > 0 ? " / " + formatBytes(top.totalBytes) : "");
    } else {
      els.dlBadge.style.display = "none";
      els.miniDlBanner.style.display = "none";
    }

    if (!state.downloads.length) {
      els.downloadList.innerHTML =
        '<div class="empty-state">Belum ada unduhan atau riwayat unduhan. Mulai unduh file dari browser.</div>';
      return;
    }

    els.downloadList.innerHTML = state.downloads
      .map((item) => {
        const pct = Math.max(0, Math.min(100, Number(item.progress) || 0));
        const sizeText =
          item.totalBytes > 0
            ? `${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}`
            : formatBytes(item.downloadedBytes);
        const canCancel = item.status === "downloading" || item.status === "paused";

        return `
          <div class="item-card">
            <div class="item-top">
              <div class="item-title">${escapeHtml(item.fileName)}</div>
              <span class="status-pill ${statusClass(item.status)}">${escapeHtml(statusLabel(item.status))}</span>
            </div>
            <div class="progress-track">
              <div class="progress-fill" style="width: ${pct}%;"></div>
            </div>
            <div class="item-meta">
              <span><strong>${pct}%</strong> • ${escapeHtml(sizeText)}</span>
              <span>${escapeHtml(item.updatedAt || "")}</span>
            </div>
            <div class="item-actions">
              ${
                canCancel
                  ? `<button class="btn-ghost" data-cancel-dl="${escapeAttr(item.id)}">Batalkan</button>`
                  : ""
              }
              ${
                item.url && !item.url.startsWith("blob:")
                  ? `<button class="btn-mini" data-redownload-url="${escapeAttr(item.url)}" data-redownload-name="${escapeAttr(item.fileName)}">Unduh Ulang</button>`
                  : ""
              }
              <button class="btn-ghost" data-remove-dl="${escapeAttr(item.id)}">Hapus</button>
            </div>
          </div>`;
      })
      .join("");
  }

  function triggerDownload(url, customName) {
    const cleanUrl = (url || "").trim();
    if (!cleanUrl) return;
    const cleanName = guessMediaName(cleanUrl, customName);

    if (window.AndroidBridge && typeof window.AndroidBridge.startDownloadFromWeb === "function") {
      window.AndroidBridge.startDownloadFromWeb(cleanUrl, cleanName);
    } else {
      const id = String(Date.now());
      upsertDownloadItem({
        id,
        fileName: cleanName,
        url: cleanUrl,
        progress: 15,
        downloadedBytes: 150000,
        totalBytes: 1000000,
        status: "downloading"
      });
      let p = 15;
      fallbackTimers[id] = setInterval(() => {
        p += 25;
        if (p >= 100) {
          clearInterval(fallbackTimers[id]);
          delete fallbackTimers[id];
          upsertDownloadItem({
            id,
            fileName: cleanName,
            url: cleanUrl,
            progress: 100,
            downloadedBytes: 1000000,
            totalBytes: 1000000,
            status: "completed"
          });
        } else {
          upsertDownloadItem({
            id,
            fileName: cleanName,
            url: cleanUrl,
            progress: p,
            downloadedBytes: p * 10000,
            totalBytes: 1000000,
            status: "downloading"
          });
        }
      }, 450);
    }
  }

  window.onNativeDownloadUpdate = function (rawPayload) {
    try {
      const data = typeof rawPayload === "string" ? JSON.parse(rawPayload) : rawPayload;
      if (data) {
        upsertDownloadItem(data);
      }
    } catch (_) {}
  };

  window.onNativePageEvent = function (rawPayload) {
    try {
      const data = typeof rawPayload === "string" ? JSON.parse(rawPayload) : rawPayload;
      if (data && data.url && !data.url.startsWith("file:///android_asset/")) {
        els.currentPageLabel.textContent = data.url;
      }
    } catch (_) {}
  };

  window.onNativeAddFavorite = function (rawPayload) {
    try {
      const data = typeof rawPayload === "string" ? JSON.parse(rawPayload) : rawPayload;
      if (!data || !data.url) return;
      const targetUrl = String(data.url).trim();
      if (!targetUrl || targetUrl.startsWith("file:///android_asset/")) return;

      let favTitle = (data.title || "").trim();
      if (!favTitle) {
        try {
          favTitle = new URL(targetUrl).hostname.replace(/^www\./, "");
        } catch (_) {
          favTitle = targetUrl;
        }
      }

      if (!isFavorited(targetUrl)) {
        state.favorites.unshift({
          title: favTitle,
          url: targetUrl
        });
        saveJson(STORAGE_KEYS.FAVORITES, state.favorites);
        updateFavIcon();
        renderLibrary();
      }
    } catch (_) {}
  };

  function escapeHtml(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function escapeAttr(str) {
    return escapeHtml(str).replace(/'/g, "&#39;");
  }

  if (els.homeUrlForm && els.homeUrlInput) {
    els.homeUrlForm.addEventListener("submit", (e) => {
      e.preventDefault();
      const val = els.homeUrlInput.value.trim();
      if (!val) return;
      switchTab("browser");
      openUrl(val);
      els.homeUrlInput.blur();
    });
  }

  if (els.btnTabs) {
    els.btnTabs.addEventListener("click", () => {
      if (window.AndroidBridge && typeof window.AndroidBridge.openTabManager === "function") {
        window.AndroidBridge.openTabManager();
      }
    });
  }

  els.btnHome.addEventListener("click", showHome);
  els.btnFav.addEventListener("click", toggleFavorite);

  els.btnBack.addEventListener("click", () => {
    if (hasNativeWebView()) {
      if (state.navIndex > 0) {
        state.navIndex -= 1;
        openUrl(state.navHistory[state.navIndex], false);
      } else {
        showHome();
      }
      return;
    }
    if (state.navIndex > 0) {
      state.navIndex -= 1;
      openUrl(state.navHistory[state.navIndex], false);
    } else {
      showHome();
    }
  });

  els.btnForward.addEventListener("click", () => {
    if (state.navIndex < state.navHistory.length - 1) {
      state.navIndex += 1;
      openUrl(state.navHistory[state.navIndex], false);
    }
  });

  els.btnReload.addEventListener("click", () => {
    if (state.currentUrl) {
      if (hasNativeWebView()) {
        window.AndroidBridge.openUrlInWebView(state.currentUrl);
      } else {
        els.webFrame.src = state.currentUrl;
      }
    }
  });

  document.querySelectorAll("[data-url]").forEach((el) => {
    el.addEventListener("click", () => {
      switchTab("browser");
      openUrl(el.dataset.url);
    });
  });

  document.querySelectorAll(".nav-btn").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  });

  els.btnJumpDownloads.addEventListener("click", () => switchTab("downloads"));

  els.btnClearDownloads.addEventListener("click", () => {
    state.downloads = state.downloads.filter((d) => d.status === "downloading");
    saveJson(STORAGE_KEYS.DOWNLOADS, state.downloads);
    renderDownloads();
  });

  els.btnClearHistory.addEventListener("click", () => {
    state.visitHistory = [];
    saveJson(STORAGE_KEYS.HISTORY, []);
    renderLibrary();
  });

  document.addEventListener("click", (e) => {
    const target = e.target;
    if (!(target instanceof HTMLElement)) return;

    if (target.dataset.openUrl) {
      switchTab("browser");
      openUrl(target.dataset.openUrl);
    } else if (target.dataset.removeFav) {
      state.favorites = state.favorites.filter((f) => f.url !== target.dataset.removeFav);
      saveJson(STORAGE_KEYS.FAVORITES, state.favorites);
      updateFavIcon();
      renderLibrary();
    } else if (target.dataset.cancelDl) {
      cancelDownload(target.dataset.cancelDl);
    } else if (target.dataset.removeDl) {
      state.downloads = state.downloads.filter((d) => String(d.id) !== String(target.dataset.removeDl));
      saveJson(STORAGE_KEYS.DOWNLOADS, state.downloads);
      renderDownloads();
    } else if (target.dataset.redownloadUrl) {
      triggerDownload(target.dataset.redownloadUrl, target.dataset.redownloadName || "");
    }
  });

  if (els.btnPreviewMenu && els.previewMenuDropdown) {
    els.btnPreviewMenu.addEventListener("click", (e) => {
      e.stopPropagation();
      const isOpen = els.previewMenuDropdown.style.display === "flex";
      els.previewMenuDropdown.style.display = isOpen ? "none" : "flex";
    });

    els.previewMenuDropdown.addEventListener("click", (e) => {
      const btn = e.target.closest("[data-preview-action]");
      if (!btn) return;
      const action = btn.dataset.previewAction;
      els.previewMenuDropdown.style.display = "none";

      if (action === "home") {
        showHome();
      } else if (action === "back") {
        if (state.navIndex > 0) {
          state.navIndex -= 1;
          openUrl(state.navHistory[state.navIndex], false);
        } else {
          showHome();
        }
      } else if (action === "forward") {
        if (state.navIndex < state.navHistory.length - 1) {
          state.navIndex += 1;
          openUrl(state.navHistory[state.navIndex], false);
        }
      } else if (action === "reload") {
        if (state.currentUrl) {
          els.webFrame.src = state.currentUrl;
        }
      } else if (action === "external") {
        if (state.currentUrl) {
          window.open(state.currentUrl, "_blank", "noopener,noreferrer");
        }
      } else if (action === "fav") {
        toggleFavorite();
      } else if (action === "downloads") {
        showHome();
        switchTab("downloads");
      }
    });

    document.addEventListener("click", () => {
      if (els.previewMenuDropdown) {
        els.previewMenuDropdown.style.display = "none";
      }
    });
  }

  renderLibrary();
  renderDownloads();
  updateFavIcon();
})();
