(function () {
  "use strict";

  var REPO = "HydraKernelo/HydraSU";
  var FALLBACK = {
    tag: "v2.08",
    code: "40208",
    date: "2026-12-10",
    assets: {
      apk: {
        name: "HydraSU_v2.08_40208-release.apk",
        url: "https://github.com/HydraKernelo/HydraSU/releases/download/v2.08/HydraSU_v2.08_40208-release.apk",
        size: 18219717
      },
      lkm: {
        name: "HydraSU_v2.08_LKM_all_kmi.zip",
        url: "https://github.com/HydraKernelo/HydraSU/releases/download/v2.08/HydraSU_v2.08_LKM_all_kmi.zip",
        size: 907956
      },
      console: {
        name: "HydraSU_Standalone_Console_v3.2.zip",
        url: "https://github.com/HydraKernelo/HydraSU/releases/download/v2.08/HydraSU_Standalone_Console_v3.2.zip",
        size: 1182243
      },
      autostart: {
        name: "HydraSU_AutoStart_v2.5.zip",
        url: "https://github.com/HydraKernelo/HydraSU/releases/download/v2.08/HydraSU_AutoStart_v2.5.zip",
        size: 2239
      }
    }
  };

  var I18N = {
    en: {
      "nav.features": "Features",
      "nav.download": "Download",
      "nav.arch": "Architecture",
      "nav.kmi": "Kernels",
      "nav.guide": "Guide",
      "nav.roadmap": "Roadmap",
      "nav.faq": "FAQ",
      "hero.eyebrow": "Based on KernelSU-Next · GPL-3.0 Open Source",
      "hero.subtitle": "Stealth-Oriented LKM Root Solution for Android GKI 2.0",
      "hero.desc": "Designed around clean stealth boundaries, post-uninstall browser controllability, and pure LKM portability. Ships all 8 prebuilt KMI drivers (android12-5.10 to android17-6.18), 0-second kernel hiding, Parasite Workbench, Standalone Console, and native Liquid Glass UI.",
      "hero.guideBtn": "Install & Upgrade Guide",
      "hero.repoBtn": "GitHub Source",
      "meta.title": "Latest Stable Build",
      "meta.kmiKey": "KMI Coverage",
      "meta.kmiVal": "8 GKI 2.0 Targets (5.10 – 6.18)",
      "meta.modeKey": "Architecture",
      "meta.modeVal": "Pure LKM · Dual Control",
      "meta.dateKey": "Release Date",
      "meta.signKey": "APK Signature",
      "common.copy": "Copy",
      "common.copied": "Copied",
      "common.download": "Download APK",
      "common.downloadZip": "Download LKM Bundle",
      "common.downloadModule": "Download Module ZIP",
      "features.kicker": "Core Capabilities",
      "features.title": "Core Capabilities",
      "features.desc": "Preserves universal GKI LKM compatibility while hardening kernel hiding and operational control.",
      "f1.title": "Full GKI 2.0 KMI Coverage",
      "f1.body": "Bundles 8 prebuilt kernelsu.ko modules covering android12-5.10 through android17-6.18 with automatic device matching.",
      "f2.title": "0-Second Kernel Hiding",
      "f2.body": "Native hydra_uname and hydra_pathhide ioctl handlers sync utsname, /proc/version, and path hiding instantaneously without SELinux Fix.",
      "f3.title": "Parasite & Standalone Consoles",
      "f3.body": "Token-protected console at 127.0.0.1:38214. Switch to Standalone + AutoStart modules to keep full control after uninstalling the manager APK.",
      "f4.title": "Launcher Disguise & Quiet Mode",
      "f4.body": "Four system-style launcher appearances, icon hiding, and one-tap Quiet Inspection Mode with automatic state snapshot restore.",
      "f5.title": "Stealth Health Check & Audit",
      "f5.body": "Live LKM driver capability check, module state audit, /data/local/tmp cleanup, TrickyStore/Zygisk status, and sulog inspection.",
      "f6.title": "Native Liquid Glass UI",
      "f6.body": "Crafted with Jetpack Compose and AGSL refraction shaders across Light, Dark, and Pure Black AMOLED themes.",
      "dl.kicker": "Releases & Assets",
      "dl.title": "Download Center",
      "dl.desc": "Automatically synced with the latest GitHub Release. Switch mirror routes if GitHub direct download is slow.",
      "dl.mDirect": "GitHub Direct",
      "dl.mProxy": "Mirror gh-proxy",
      "dl.mFast": "Mirror ghfast",
      "dl.apkTag": "Manager APK",
      "dl.apkTitle": "HydraSU Manager APK",
      "dl.apkDesc": "Includes all 8 KMI drivers and ksud with dedicated io.hydra.kernel package ID and pinned v2 signature.",
      "dl.lkmTag": "Kernel Modules",
      "dl.lkmTitle": "All-KMI .ko Bundle",
      "dl.lkmDesc": "Archive of android12-5.10 to android17-6.18 kernelsu.ko builds for CLI patching or recovery.",
      "dl.consoleTag": "Managerless Mode",
      "dl.consoleTitle": "Standalone Console Module",
      "dl.consoleDesc": "Self-contained busybox httpd + CGI web console at 127.0.0.1:38214 when the manager APK is uninstalled.",
      "dl.autoTag": "Port Arbitration",
      "dl.autoTitle": "AutoStart Arbitration Module",
      "dl.autoDesc": "Arbitrates ult_mode on boot so Parasite Workbench and Standalone Console never collide on port 38214.",
      "dl.signTitle": "Official APK Signing Certificate (Pinned v2 Signature for KernelSU)",
      "dl.copySign": "Copy Fingerprint",
      "dl.notesSummary": "View Latest Release Notes",
      "arch.kicker": "Dual Control Architecture",
      "arch.title": "Dual Control Architecture",
      "arch.desc": "Use the native manager plus Parasite Workbench daily, or switch cleanly to Managerless Mode while sharing /data/adb/hydra.",
      "arch.m1Title": "Standard LKM + Parasite Workbench",
      "arch.m1a": "Full native HydraSU Manager UI for modules, app profiles, and stealth settings",
      "arch.m1b": "ParasiteService exposes a browser workbench at 127.0.0.1:38214",
      "arch.m1c": "Supports four system launcher disguises or complete launcher icon hiding",
      "arch.m2Title": "Ultimate Stealth (Managerless Mode)",
      "arch.m2a": "4-step wizard disables ParasiteService, flashes AutoStart + Standalone Console, and enables ult_mode",
      "arch.m2b": "Uninstall the HydraSU Manager APK cleanly without leaving app package traces",
      "arch.m2c": "Continue managing modules, root grants, and kernel stealth over localhost token URL",
      "kmi.kicker": "Supported Kernels",
      "kmi.title": "Supported GKI 2.0 Matrix",
      "kmi.desc": "Every release compiles all 8 official GKI kernel targets cleanly via CI.",
      "kmi.colKmi": "GKI KMI Target",
      "kmi.colArch": "Arch",
      "kmi.colMode": "Mode",
      "kmi.colArtifact": "Bundled Driver File",
      "kmi.colStatus": "Status",
      "kmi.bundled": "Bundled + Archived",
      "guide.kicker": "Quick Start",
      "guide.title": "Install & Upgrade Guide",
      "guide.desc": "Note: Installing a new Manager APK does not update the .ko already flashed in boot. Tap Direct Install in Home and reboot once.",
      "guide.tabInstall": "Fresh Install",
      "guide.tabUpgrade": "Upgrade LKM Driver",
      "guide.tabUltimate": "Managerless Mode",
      "g.i1t": "Extract Stock Image",
      "g.i1b": "Obtain boot.img or init_boot.img matching your exact installed ROM build.",
      "g.i2t": "Patch via HydraSU",
      "g.i2b": "Install HydraSU APK, tap Install -> Select and Patch a File to inject the matching KMI .ko.",
      "g.i3t": "Flash & Reboot",
      "g.i3b": "Flash the patched image in fastboot and boot normally.",
      "g.u1t": "Update Manager APK",
      "g.u1b": "Install the latest HydraSU APK. Home will flag if the running kernel .ko is older than the bundled driver.",
      "g.u2t": "Tap Direct Install",
      "g.u2b": "Go to Home -> Install -> Direct Install to write the updated .ko into your active slot.",
      "g.u3t": "Reboot Once",
      "g.u3b": "After rebooting, Stealth Health Check reports ready and all 0-second kernel toggles take effect immediately.",
      "g.l1t": "Run Wizard Step 1",
      "g.l1b": "Open Ultimate Stealth Wizard to stop ParasiteService and flash AutoStart + Standalone Console modules.",
      "g.l2t": "Save Console Token",
      "g.l2b": "Copy the full 127.0.0.1:38214 URL containing your persistent token.",
      "g.l3t": "Reboot & Verify",
      "g.l3b": "Reboot and confirm the browser console loads modules and root controls cleanly.",
      "g.l4t": "Uninstall Manager",
      "g.l4b": "Uninstall the HydraSU APK to leave zero manager footprint on the device.",
      "road.kicker": "Development Roadmap",
      "road.title": "Roadmap",
      "road.desc": "Built for clear stealth boundaries, safe rollback, and universal LKM portability.",
      "road.r1t": "Stealth Loop & Direct Kernel Config",
      "road.r1d": "Health check card, 4-step Managerless wizard, AutoStart v2.5 arbitration, quiet mode, and ksu_cred config reading without SELinux Fix.",
      "road.r2t": "0-Second Kernel Hiding & Update Reliability",
      "road.r2d": "Native feature IDs 10004/10005, fixmap ksu_patch_text .rodata safety, live LKM check, and multi-mirror update detection.",
      "road.r3t": "Workbench Fixes & Dedicated Hydra Tab",
      "road.r3d": "Fix ParasiteService binary upload and Standalone /apps JSON contract; separate Hydra features into their own bottom tab.",
      "road.r4t": "Expanded LKM Kernel Stealth Matrix",
      "road.r4d": "Pure-LKM /proc/cmdline bootloader sanitization, pathhide statx/faccessat2 hooks, custom umount rules, and scenario presets.",
      "road.r5t": "Full Backup & 120Hz Polish",
      "road.r5d": "Import/export root allowlists and stealth configs, boot backup verification, and Liquid Glass high-refresh tuning.",
      "faq.title": "Frequently Asked Questions",
      "faq.q1": "Why did kernel name hiding not apply immediately after updating the APK",
      "faq.a1": "Updating the APK does not replace the kernelsu.ko flashed inside your boot image. Tap Home -> Install -> Direct Install and reboot once so the v2.07+ kernel module takes over.",
      "faq.q2": "Do I still need the SELinux Fix module on v2.06+",
      "faq.a2": "No. v2.06+ reads /data/adb/hydra using ksu_cred directly inside the kernel without extra sepolicy modules.",
      "faq.q3": "How do I manage root after uninstalling the APK in Managerless Mode",
      "faq.a3": "Open your saved 127.0.0.1:38214 URL in a local browser. Reinstalling the official signed HydraSU APK at any time also restores native management.",
      "faq.q4": "Which devices and kernels are supported",
      "faq.a4": "arm64-v8a Android GKI 2.0 devices running Linux 5.10, 5.15, 6.1, 6.6, 6.12, or 6.18.",
      "faq.q5": "Can third-party apps access port 38214",
      "faq.a5": "No unprivileged access is granted without the 32-char token stored inside root-only /data/adb/hydra/token, and the service binds strictly to 127.0.0.1.",
      "footer.copy": "HydraSU Project · GPL-3.0 Open Source · Built on KernelSU-Next and KernelSU"
    }
  };

  var currentLang = "zh-CN";
  var currentMirror = "direct";
  var liveData = FALLBACK;
  var zhCache = {};

  function collectZhDefaults() {
    var nodes = document.querySelectorAll("[data-i18n]");
    for (var i = 0; i < nodes.length; i++) {
      var key = nodes[i].getAttribute("data-i18n");
      if (key && !(key in zhCache)) {
        zhCache[key] = nodes[i].textContent;
      }
    }
  }

  function applyLang(lang) {
    currentLang = lang;
    document.documentElement.lang = lang;
    var nodes = document.querySelectorAll("[data-i18n]");
    for (var i = 0; i < nodes.length; i++) {
      var key = nodes[i].getAttribute("data-i18n");
      if (!key) continue;
      if (lang === "en" && I18N.en[key]) {
        nodes[i].textContent = I18N.en[key];
      } else if (zhCache[key]) {
        nodes[i].textContent = zhCache[key];
      }
    }
    var toggle = document.getElementById("lang-toggle");
    if (toggle) {
      toggle.textContent = lang === "en" ? "中" : "EN";
    }
    updateDownloadUI();
    try {
      localStorage.setItem("hydrasu_lang", lang);
    } catch (e) {}
  }

  function applyTheme(theme) {
    document.documentElement.setAttribute("data-theme", theme);
    var sun = document.getElementById("theme-icon-sun");
    var moon = document.getElementById("theme-icon-moon");
    if (sun && moon) {
      if (theme === "dark") {
        sun.classList.remove("hidden");
        moon.classList.add("hidden");
      } else {
        sun.classList.add("hidden");
        moon.classList.remove("hidden");
      }
    }
    var metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) {
      metaTheme.setAttribute("content", theme === "dark" ? "#0b0d10" : "#f6f7f9");
    }
    try {
      localStorage.setItem("hydrasu_theme", theme);
    } catch (e) {}
  }

  function formatBytes(bytes) {
    if (!bytes || bytes <= 0) return "";
    if (bytes < 1024) return bytes + " B";
    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + " KB";
    return (bytes / (1024 * 1024)).toFixed(1) + " MB";
  }

  function rewriteUrl(url) {
    if (!url) return url;
    if (currentMirror === "ghproxy") return "https://gh-proxy.com/" + url;
    if (currentMirror === "ghfast") return "https://ghfast.top/" + url;
    return url;
  }

  function updateDownloadUI() {
    var tag = liveData.tag || FALLBACK.tag;
    var code = liveData.code || FALLBACK.code;

    var heroLabel = document.getElementById("hero-dl-label");
    if (heroLabel) {
      heroLabel.textContent = (currentLang === "en" ? "Download Latest " : "下载最新版 ") + tag;
    }

    var badge = document.getElementById("meta-version-badge");
    if (badge) badge.textContent = tag + " / " + code;

    var dateEl = document.getElementById("meta-release-date");
    if (dateEl && liveData.date) dateEl.textContent = liveData.date;

    var syncEl = document.getElementById("release-sync-status");
    if (syncEl) {
      syncEl.textContent = (currentLang === "en" ? "Showing Release: " : "当前展示版本：") + tag + " (" + code + ")";
    }

    ["apk", "lkm", "console", "autostart"].forEach(function (k) {
      var item = (liveData.assets && liveData.assets[k]) || FALLBACK.assets[k];
      if (!item) return;
      var nEl = document.getElementById("name-" + k);
      var sEl = document.getElementById("size-" + k);
      if (nEl) nEl.textContent = item.name;
      if (sEl && item.size) sEl.textContent = formatBytes(item.size);
    });

    var links = document.querySelectorAll(".download-link");
    for (var i = 0; i < links.length; i++) {
      var key = links[i].getAttribute("data-asset");
      var assetObj = (liveData.assets && liveData.assets[key]) || FALLBACK.assets[key];
      if (assetObj && assetObj.url) {
        links[i].setAttribute("href", rewriteUrl(assetObj.url));
      }
    }

    if (liveData.body) {
      var notesEl = document.getElementById("release-notes-body");
      if (notesEl) notesEl.textContent = liveData.body;
    }
  }

  function parseReleasePayload(json) {
    if (!json || !json.tag_name || !Array.isArray(json.assets)) return null;
    var parsed = {
      tag: json.tag_name,
      code: "",
      date: (json.published_at || "").slice(0, 10) || FALLBACK.date,
      body: json.body || "",
      assets: {
        apk: FALLBACK.assets.apk,
        lkm: FALLBACK.assets.lkm,
        console: FALLBACK.assets.console,
        autostart: FALLBACK.assets.autostart
      }
    };

    for (var i = 0; i < json.assets.length; i++) {
      var a = json.assets[i];
      var n = a.name || "";
      var info = { name: n, url: a.browser_download_url, size: a.size || 0 };
      if (n.endsWith(".apk")) {
        parsed.assets.apk = info;
        var m = n.match(/_(\d+)(?:-|\.)/);
        if (m) parsed.code = m[1];
      } else if (n.indexOf("LKM_all_kmi") !== -1) {
        parsed.assets.lkm = info;
      } else if (n.indexOf("Standalone_Console") !== -1) {
        parsed.assets.console = info;
      } else if (n.indexOf("AutoStart") !== -1) {
        parsed.assets.autostart = info;
      }
    }

    if (!parsed.code) parsed.code = FALLBACK.code;
    return parsed;
  }

  function fetchLatestRelease() {
    var api = "https://api.github.com/repos/" + REPO + "/releases/latest";
    var endpoints = [
      api,
      "https://gh-proxy.com/" + api,
      "https://ghfast.top/" + api
    ];

    function tryNext(idx) {
      if (idx >= endpoints.length) return;
      var controller = typeof AbortController !== "undefined" ? new AbortController() : null;
      var timer = controller ? setTimeout(function () { controller.abort(); }, 6000) : null;
      fetch(endpoints[idx], {
        headers: { "Accept": "application/vnd.github+json" },
        signal: controller ? controller.signal : undefined
      })
        .then(function (res) {
          if (timer) clearTimeout(timer);
          if (!res.ok) throw new Error("HTTP " + res.status);
          return res.json();
        })
        .then(function (json) {
          var parsed = parseReleasePayload(json);
          if (!parsed) throw new Error("Invalid release payload");
          liveData = parsed;
          updateDownloadUI();
        })
        .catch(function () {
          if (timer) clearTimeout(timer);
          tryNext(idx + 1);
        });
    }

    tryNext(0);
  }

  function initInteractions() {
    var mirrorBtns = document.querySelectorAll("[data-mirror]");
    for (var i = 0; i < mirrorBtns.length; i++) {
      mirrorBtns[i].addEventListener("click", function () {
        currentMirror = this.getAttribute("data-mirror") || "direct";
        for (var j = 0; j < mirrorBtns.length; j++) {
          mirrorBtns[j].classList.toggle("active", mirrorBtns[j] === this);
        }
        updateDownloadUI();
      });
    }

    var guideBtns = document.querySelectorAll("[data-guide]");
    var guidePanels = document.querySelectorAll(".guide-panel");
    for (var g = 0; g < guideBtns.length; g++) {
      guideBtns[g].addEventListener("click", function () {
        var target = this.getAttribute("data-guide");
        for (var j = 0; j < guideBtns.length; j++) {
          var isMe = guideBtns[j] === this;
          guideBtns[j].classList.toggle("active", isMe);
          guideBtns[j].setAttribute("aria-selected", isMe ? "true" : "false");
        }
        for (var p = 0; p < guidePanels.length; p++) {
          guidePanels[p].classList.toggle("active", guidePanels[p].id === "guide-" + target);
        }
      });
    }

    var copyBtns = document.querySelectorAll(".copy-btn");
    for (var c = 0; c < copyBtns.length; c++) {
      copyBtns[c].addEventListener("click", function () {
        var btn = this;
        var val = btn.getAttribute("data-copy") || "";
        var origKey = btn.getAttribute("data-i18n");
        var copiedText = currentLang === "en" ? I18N.en["common.copied"] : "已复制";
        if (navigator.clipboard && navigator.clipboard.writeText) {
          navigator.clipboard.writeText(val).then(function () {
            btn.textContent = copiedText;
            setTimeout(function () {
              btn.textContent = currentLang === "en" && origKey && I18N.en[origKey]
                ? I18N.en[origKey]
                : (zhCache[origKey] || "复制");
            }, 1500);
          });
        }
      });
    }

    var themeBtn = document.getElementById("theme-toggle");
    if (themeBtn) {
      themeBtn.addEventListener("click", function () {
        var cur = document.documentElement.getAttribute("data-theme") || "dark";
        applyTheme(cur === "dark" ? "light" : "dark");
      });
    }

    var langBtn = document.getElementById("lang-toggle");
    if (langBtn) {
      langBtn.addEventListener("click", function () {
        applyLang(currentLang === "zh-CN" ? "en" : "zh-CN");
      });
    }
  }

  collectZhDefaults();

  var savedTheme = "dark";
  var savedLang = "zh-CN";
  try {
    savedTheme = localStorage.getItem("hydrasu_theme") || "dark";
    savedLang = localStorage.getItem("hydrasu_lang") || "zh-CN";
  } catch (e) {}

  applyTheme(savedTheme);
  if (savedLang === "en") applyLang("en");
  initInteractions();
  updateDownloadUI();
  fetchLatestRelease();
})();
