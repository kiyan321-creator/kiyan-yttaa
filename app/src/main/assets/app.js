(function () {
  const STORAGE_KEYS = {
    FAVORITES: "ky_favorites_v1",
    HISTORY: "ky_history_v1",
    DOWNLOADS: "ky_downloads_v1"
  };

  const DEFAULT_FAVORITES = [
    { title: "Animasu", url: "https://animasu.me/" },
    { title: "SSSTik", url: "https://ssstik.io/id" },
    { title: "SaveFrom", url: "https://savefrom.co.id/youtube-video-downloader" },
    { title: "Vookmail", url: "https://www.vookmail.com/temporary-email-generator" }
  ];

  const els = {
    currentPageLabel: document.getElementById("current-page-label"),
    urlInput: document.getElementById("url-input"),
    btnGo: document.getElementById("btn-go"),
    btnBack: document.getElementById("btn-back"),
    btnForward: document.getElementById("btn-forward"),
    btnReload: document.getElementById("btn-reload"),
    btnFav: document.getElementById("btn-fav"),
    btnHome: document.getElementById("btn-home"),
    homeDashboard: document.getElementById("home-dashboard"),
    webFrame: document.getElementById("web-frame"),
    downloadList: document.getElementById("download-list"),
    favoritesList: document.getElementById("favorites-list"),
    historyList: document.getElementById("history-list"),
    btnClearDownloads: document.getElementById("btn-clear-downloads"),
    btnClearHistory: document.getElementById("btn-clear-history"),
    directDlUrl: document.getElementById("direct-dl-url"),
    directDlName: document.getElementById("direct-dl-name"),
    btnStartDirectDl: document.getElementById("btn-start-direct-dl"),
    dlBadge: document.getElementById("dl-badge"),
    miniDlBanner: document.getElementById("mini-dl-banner"),
    miniDlTitle: document.getElementById("mini-dl-title"),
    miniDlSub: document.getElementById("mini-dl-sub"),
    btnJumpDownloads: document.getElementById("btn-jump-downloads")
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

    els.urlInput.value = target;
    els.currentPageLabel.textContent = state.currentTitle + " • " + target;

    addVisitHistory(state.currentTitle, target);
    updateFavIcon();
    highlightChip(target);

    if (window.AndroidBridge && typeof window.AndroidBridge.openExternalOrWebUrl === "function") {
      window.AndroidBridge.openExternalOrWebUrl(target);
    } else {
      window.location.href = target;
    }
  }

  function showHome() {
    state.currentUrl = "";
    state.currentTitle = "Beranda";
    els.urlInput.value = "";
    els.currentPageLabel.textContent = "Beranda • Anime Glass Hub";
    if (els.webFrame) {
      els.webFrame.style.display = "none";
      els.webFrame.src = "about:blank";
    }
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

    const record = {
      id,
      fileName: payload.fileName || prev.fileName || "file_unduhan",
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

  function statusLabel(status) {
    switch (status) {
      case "completed":
        return "Selesai";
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
        '<div class="empty-state">Belum ada unduhan atau riwayat unduhan. Mulai unduh file dari browser atau kolom di atas.</div>';
      return;
    }

    els.downloadList.innerHTML = state.downloads
      .map((item) => {
        const pct = Math.max(0, Math.min(100, Number(item.progress) || 0));
        const sizeText =
          item.totalBytes > 0
            ? `${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}`
            : formatBytes(item.downloadedBytes);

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
    const cleanName = (customName || "").trim();

    if (window.AndroidBridge && typeof window.AndroidBridge.startDownloadFromWeb === "function") {
      window.AndroidBridge.startDownloadFromWeb(cleanUrl, cleanName);
    } else {
      const id = String(Date.now());
      const guessed = cleanName || cleanUrl.split("/").pop().split("?")[0] || "file_unduhan.bin";
      upsertDownloadItem({
        id,
        fileName: guessed,
        url: cleanUrl,
        progress: 15,
        downloadedBytes: 150000,
        totalBytes: 1000000,
        status: "downloading"
      });
      let p = 15;
      const timer = setInterval(() => {
        p += 25;
        if (p >= 100) {
          clearInterval(timer);
          upsertDownloadItem({
            id,
            fileName: guessed,
            url: cleanUrl,
            progress: 100,
            downloadedBytes: 1000000,
            totalBytes: 1000000,
            status: "completed"
          });
        } else {
          upsertDownloadItem({
            id,
            fileName: guessed,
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
        els.urlInput.value = data.url;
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

  els.btnGo.addEventListener("click", () => openUrl(els.urlInput.value));
  els.urlInput.addEventListener("keydown", (e) => {
    if (e.key === "Enter") openUrl(els.urlInput.value);
  });

  els.btnHome.addEventListener("click", showHome);
  els.btnFav.addEventListener("click", toggleFavorite);

  els.btnBack.addEventListener("click", () => {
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
      openUrl(state.currentUrl, false);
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

  els.btnStartDirectDl.addEventListener("click", () => {
    triggerDownload(els.directDlUrl.value, els.directDlName.value);
    els.directDlUrl.value = "";
    els.directDlName.value = "";
  });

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
    } else if (target.dataset.removeDl) {
      state.downloads = state.downloads.filter((d) => String(d.id) !== String(target.dataset.removeDl));
      saveJson(STORAGE_KEYS.DOWNLOADS, state.downloads);
      renderDownloads();
    } else if (target.dataset.redownloadUrl) {
      triggerDownload(target.dataset.redownloadUrl, target.dataset.redownloadName || "");
    }
  });

  renderLibrary();
  renderDownloads();
  updateFavIcon();
})();
