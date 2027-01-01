(function () {
  "use strict";

  var REPO = "HydraKernelo/HydraSU";
  var FALLBACK = {
    tag: "v2.19",
    code: "40219",
    date: "2026-12-30",
    assets: {
      apk: {
        name: "HydraSU_2.19_40219-release.apk",
        url: "https://github.com/HydraKernelo/HydraSU/releases/download/v2.19/HydraSU_2.19_40219-release.apk",
        size: 24410163
      },
      lkm: {
        name: "HydraSU_v2.19_LKM_all_kmi.zip",
        url: "https://github.com/HydraKernelo/HydraSU/releases/download/v2.19/HydraSU_v2.19_LKM_all_kmi.zip",
        size: 3258521
      },
      console: {
        name: "HydraSU_Standalone_Console_v3.7.zip",
        url: "https://github.com/HydraKernelo/HydraSU/releases/download/v2.19/HydraSU_Standalone_Console_v3.7.zip",
        size: 1187180
      },
      autostart: {
        name: "HydraSU_AutoStart_v2.5.zip",
        url: "https://github.com/HydraKernelo/HydraSU/releases/download/v2.19/HydraSU_AutoStart_v2.5.zip",
        size: 2239
      }
    }
  };

  var I18N = {
    en: {
      "nav.overview": "Overview",
      "nav.guide": "Deploy Guide",
      "nav.authors": "Authors",
      "nav.thanks": "Credits",
      "nav.donate": "Support",
      "nav.star": "Star",
      "hero.eyebrow": "Built on KernelSU-Next · Synced with Upstream & SuSFS LKM · GPL-3.0",
      "hero.subtitle": "Stealth-Oriented LKM Root Solution for Android GKI 2.0",
      "hero.desc": "Designed around clean stealth boundaries, post-uninstall browser controllability, and pure LKM portability. Ships all 8 prebuilt KMI drivers (android12-5.10 to android17-6.18), 0-second kernel hiding, Parasite Workbench, Standalone Console, SuSFS LKM loading, and native Liquid Glass UI.",
      "hero.guideBtn": "Deployment & Upgrade Guide",
      "hero.starBtn": "Star on GitHub",
      "meta.title": "Latest Stable Build",
      "meta.domainKey": "Official Domain",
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
      "features.desc": "Preserves universal GKI LKM compatibility while hardening kernel hiding, SuSFS support, and operational control.",
      "f1.title": "Full KMI & SuSFS LKM Support",
      "f1.body": "Bundles 8 prebuilt kernelsu.ko and susfs_guard_lkm.ko drivers covering android12-5.10 through android17-6.18 with auto-load and hot-unload.",
      "f2.title": "0-Second Kernel Hiding",
      "f2.body": "Native hydra_uname and hydra_pathhide ioctl handlers sync utsname, /proc/version, and path hiding instantaneously without SELinux Fix.",
      "f3.title": "Parasite & Standalone Consoles",
      "f3.body": "Token-protected console at 127.0.0.1:38214. Switch to Standalone + AutoStart modules to keep full control after uninstalling the manager APK.",
      "f4.title": "Launcher Disguise, Audit & Quiet Mode",
      "f4.body": "Four system-style launcher appearances, icon hiding, live LKM capability check, /data/local/tmp cleanup, TrickyStore/Zygisk status, and one-tap Quiet Mode with snapshot restore.",
      "f5.title": "Dual-Slot Backup & Auto-Rescue Shield",
      "f5.body": "Auto-backs up clean A/B boot and init_boot images with dirty-overwrite guard and PC Fastboot scripts; 6x VolDown in 8s or optional 3-failure guard restores stock and disables modules.",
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
      "kmi.desc": "Every release builds both kernelsu.ko and susfs_guard_lkm.ko across all 8 official GKI kernel targets via CI.",
      "kmi.colKmi": "GKI KMI Target",
      "kmi.colArch": "Arch",
      "kmi.colMode": "Mode",
      "kmi.colArtifact": "Bundled Driver File",
      "kmi.colStatus": "Status",
      "kmi.bundled": "Bundled + Archived",
      "guide.kicker": "Deployment Tutorial",
      "guide.title": "Complete Deployment Guide",
      "guide.desc": "Step-by-step guides for fresh GKI 2.0 installation, upgrading the LKM driver, Managerless Mode, SuSFS LKM, and source building.",
      "guide.tabInstall": "Fresh Install",
      "guide.tabUpgrade": "Upgrade LKM",
      "guide.tabUltimate": "Managerless Mode",
      "guide.tabSusfs": "SuSFS LKM",
      "guide.tabMigrate": "Migrate from KSU",
      "guide.tabBuild": "Build & Rescue",
      "g.i1t": "Prepare Stock Boot Image",
      "g.i1b": "Extract boot.img (common on 5.10) or init_boot.img (common on 6.1+) from your exact installed ROM package and keep an untouched backup.",
      "g.i2t": "Patch Image via HydraSU",
      "g.i2b": "Install the official signed HydraSU APK, tap Home -> Install -> Select and Patch a File to embed the matching KMI .ko automatically.",
      "g.i3t": "Test Boot Then Flash",
      "g.i3b": "Reboot to bootloader, test first via fastboot boot to ensure clean startup, then flash permanently into your active slot.",
      "g.i4t": "Verify Stealth Center",
      "g.i4b": "Open Stealth Center to confirm hydra_uname and hydra_pathhide show ready, then configure kernel hiding and disguises as needed.",
      "g.cmdInstallTitle": "ADB / Fastboot Flash Commands (adjust boot vs init_boot for your kernel)",
      "g.u1t": "Install Updated APK",
      "g.u1b": "Install the latest HydraSU APK over the previous version. On v2.19, Home detects if the running kernel .ko lags behind the bundled version.",
      "g.u2t": "Tap Direct Install",
      "g.u2b": "Tap the update card or Install -> Direct Install to write the updated .ko into your active slot.",
      "g.u3t": "Reboot Once",
      "g.u3b": "Reboot once to activate 0-second kernel toggles. SELinux Fix is no longer needed on v2.06+ and can be removed.",
      "g.l1t": "Run Wizard Step 1",
      "g.l1b": "Open Ultimate Stealth Wizard to stop ParasiteService and flash AutoStart v2.5 + Standalone Console v3.7.",
      "g.l2t": "Save Console Token",
      "g.l2b": "Copy the full 127.0.0.1:38214 URL and your persistent key in /data/adb/hydra/token.",
      "g.l3t": "Reboot & Verify Console",
      "g.l3b": "Reboot and confirm your browser console loads apps, root grants, and module controls cleanly.",
      "g.l4t": "Uninstall Manager APK",
      "g.l4b": "Uninstall the HydraSU APK to leave zero manager package footprint on the device.",
      "g.cmdUltTitle": "Standalone Console URL (add to home screen as a PWA if desired)",
      "g.s1t": "8-KMI SuSFS LKM Built In",
      "g.s1b": "Synced with latest upstream stability patches on v2.19, CI builds susfs_guard_lkm.ko across all 8 KMI targets from android12-5.10 to android17-6.18.",
      "g.s2t": "Toggle via Security Card",
      "g.s2b": "On GKI 2.0 devices, open Settings -> Security Card -> SuSFS Guard LKM to load, unload, or enable boot auto-load for your KMI.",
      "g.s3t": "Inspect Features via ksud",
      "g.s3b": "Run ksud feature list to inspect su_compat, kernel_umount, shell_su_adb_only, hydra_uname, and hydra_pathhide status.",
      "g.cmdSusfsTitle": "Feature & Driver Verification Commands",
      "g.m1t": "Back Up Stock Image (Modules Stay Intact)",
      "g.m1b": "Keep a matching stock boot.img or init_boot.img as fallback. When migrating from KernelSU / KernelSU-Next, /data/adb/modules stays intact without reinstalling modules.",
      "g.m2t": "Install Signed APK & Direct Install LKM",
      "g.m2b": "Install HydraSU (package io.hydra.kernel, signature size 0x307), then run Home -> Install -> Direct Install to match your KMI and archive clean A/B stock backups.",
      "g.m3t": "Reboot, Verify & Clean Legacy Modules",
      "g.m3b": "Reboot once, confirm hydra_uname and hydra_pathhide readiness, run Batch scan for sensitive apps, and remove any legacy SELinux Fix module.",
      "g.cmdMigrateTitle": "Post-Migration & Rescue Verification Commands",
      "g.b1t": "Build Manager from Source",
      "g.b1b": "Clone HydraKernelo/HydraSU on branch dev and build the Android APK with Gradle; use GitHub Actions for all 8 GKI KMI drivers.",
      "g.b2t": "v2.13 Rescue Shield & Key-Combo Rollback",
      "g.b2b": "Input capture stays active through late boot logo and full bootanim. Press VolDown 6x in 8s to verify and reflash stock while disabling modules (3x-5x stays Safe Mode), or enable optional 3-failure keyless rollback.",
      "g.b3t": "PC Fastboot One-Click Bundle",
      "g.b3b": "Direct install, OTA, and local patching archive clean original images plus rescue_fastboot_win.bat and rescue_fastboot.sh inside Download/HydraSU_Backups/ for clean rollback anytime.",
      "g.cmdBuildTitle": "Source Build Commands",
      "road.kicker": "Development Roadmap",
      "road.title": "Roadmap",
      "road.desc": "Built for clear stealth boundaries, safe rollback, and universal LKM portability.",
      "road.r1t": "Stealth Loop & Direct Kernel Config",
      "road.r1d": "Health check card, 4-step Managerless wizard, AutoStart v2.5 arbitration, quiet mode, and ksu_cred config reading without SELinux Fix.",
      "road.r2t": "0-Second Kernel Hiding & Upstream Sync",
      "road.r2d": "Native feature IDs 10004/10005, fixmap ksu_patch_text .rodata safety, live LKM check, multi-mirror update detection, and full KernelSU-Next + SuSFS LKM sync.",
      "road.r3t": "Workbench Fixes & Dedicated Hydra Tab",
      "road.r3d": "Fix ParasiteService binary upload and /modweb/ routing; separate Hydra features into their own 5th bottom tab.",
      "road.r4t": "Full SUSFS Persistence Engine",
      "road.r4d": "Expose ksud susfs controls (hide-mounts, AVC spoof, cmdline spoof, custom path/map rules) with boot auto-replay.",
      "road.r5t": "Auto-Adapt Ecosystem, WebUI Shim v3.4 & KPM (Beta)",
      "road.r5d": "Add resetprop consistency sync, zero-config module stealth auto-adapt, auto WebUI bridge shim, community JSON preset subscription, sanitized diagnostics, repo mirror prefix, and experimental KPM (Beta) manager.",
      "road.r6t": "Full Bilingual UI, Pre-Flash Audit & Community Catalog",
      "road.r6d": "Add complete EN / zh-rCN i18n, pre-flash module safety check dialog, 3 built-in App Profile security presets, automated regression suite, Telegram/NapCatQQ release notifier, and static community catalog.",
      "road.r7t": "A/B Dual-Slot Backup & Auto-Rescue Shield",
      "road.r7d": "Auto-backup clean stock A/B boot / init_boot images with PC Fastboot rescue script export; press VolDown 6x in 8s on late boot-logo or boot-animation hang to restore stock and disable modules (3x-5x remains Safe Mode), plus optional keyless auto-rescue after 3 consecutive boot failures, Settings stability fixes, and complete zh-rCN i18n.",
      "road.r8t": "Scenario Presets, Config Bundle & Console v3.5",
      "road.r8d": "Add Banking/Gaming/Daily reversible stealth presets with target app detection, SHA-256 verified HydraSU config bundle export/restore, unified rescue endpoints across both consoles (Standalone Console v3.5), macOS CI fault tolerance, and official 0x307-signed GitHub Release v2.14.",
      "road.r9t": "Categorized Hydra Center, SUSFS & Soft-Reboot Fixes",
      "road.r9d": "Reorganize Hydra tab into Stealth, Control, Rescue, and Extensions categories; fix pathhide vs susfs_guard_lkm/avc_spoof load freeze, soft-reboot post-fs-data/timeout hangs, modal occlusion, switch backgrounds, blank token URL, and narrow-screen button clipping.",
      "road.r10t": "Upstream KernelSU Magica Late-Load (Beta)",
      "road.r10d": "Port upstream tiann/KernelSU Magica (Permissive SELinux only, no exploits) across ksud, JNI/AppZygote, Beta control card, auto-start toggle, and jailbreak-mode reboot/flash safety guards.",
      "road.r11t": "Backstack Fix, Console Default OFF & Rescue Guard",
      "road.r11d": "Fix the Hydra tab back-to-launcher loop, default ParasiteService browser console to OFF, and block partition flashing in ksud rescue restore during late-load mode with a read-only UI notice.",
      "road.r12t": "Minimalist Splash, Jailbreak Loop, Audit & Console v3.6",
      "road.r12d": "Add restrained fade-in startup animation, SUSFS replay and persistent late-load logs, upstream PR #4128/#4109/#4081/#4124, 6-point per-app stealth audit, declarative hydra_card.json module cards, dual console v3.6 scenario switching, and liquid glass scroll-time optimization.",
      "road.r13t": "Upstream Fixes, Quick Tile, Batch Audit v2 & Console v3.7",
      "road.r13d": "Sync PR #4141/#4137/#4133; add Quick Settings Quiet Mode tile; sensitive app batch scanning, non-root batch umount isolation, and report export; hydrasu-card-v1 validator and three-way parity across Manager, ParasiteService, and Standalone Console v3.7 with synced community docs.",
      "cmp.kicker": "Positioning",
      "cmp.title": "How HydraSU Compares",
      "cmp.desc": "Each root solution targets a different workflow. HydraSU focuses on pure GKI 2.0 LKM portability, post-uninstall browser control, and dual-slot rescue safety.",
      "cmp.colDim": "Dimension",
      "cmp.r1k": "Primary Target",
      "cmp.r1h": "GKI 2.0 pure LKM (zero compile)",
      "cmp.r1a": "GKI 2.0 official baseline",
      "cmp.r1b": "GKI 2.0 enhanced baseline",
      "cmp.r1c": "GKI 2.0 + non-GKI backports",
      "cmp.r2k": "Managerless Browser Console",
      "cmp.r2h": "Built-in (Standalone Console v3.7)",
      "cmp.r3k": "A/B Dual-Slot Key Rescue",
      "cmp.r3h": "Built-in (6x VolDown + Fastboot)",
      "cmp.r4k": "0s Kernel Hide & Batch Audit",
      "cmp.r4h": "Built-in (10004/10005 + Batch v2)",
      "cmp.r4a": "Manual modules",
      "cmp.r4b": "Partial",
      "cmp.r4c": "Built-in extension center",
      "cmp.r5k": "Quiet Mode Quick Tile",
      "cmp.r5h": "Built-in (HydraQuietTileService)",
      "cmp.r6k": "Legacy Non-GKI (4.14 / 3.x)",
      "cmp.r6c": "Yes (manual kernel build)",
      "cmp.no": "No",
      "cmp.safeOnly": "Safe Mode only",
      "cmp.notTarget": "Not targeted",
      "wall.title": "Transparent Builds & Verified Device Wall",
      "wall.desc": "Full source and GitHub Actions CI builds are public with a pinned 0x307 signature, zero ads, and zero telemetry. Submit your daily-driver phone model and KMI to be listed on the official credits wall.",
      "wall.submit": "Submit Your Device",
      "wall.credits": "View Credits Wall",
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
      "auth.kicker": "Maintainers & Project",
      "auth.title": "Authors & Maintainers",
      "auth.desc": "HydraSU is maintained by HydraKernelo and Qingfeng with a focus on pure LKM portability, transparent stealth boundaries, and free open-source software.",
      "auth.statStars": "GitHub Stars",
      "auth.statForks": "GitHub Forks",
      "auth.statRelease": "Latest Stable",
      "auth.statKmi": "GKI 5.10 – 6.18 Targets",
      "auth.r1": "HydraSU Creator · Core Maintainer",
      "auth.b1": "Leads architecture design, LKM stealth handlers (hydra_uname, hydra_pathhide, safe ksu_patch_text), Parasite and Standalone consoles, and CI releases.",
      "auth.r2": "HydraKernel Core Maintainer",
      "auth.b2": "Co-maintains kernel adaptation, stealth strategy testing across multi-vendor GKI 2.0 devices, and daily release verification.",
      "auth.joinTg": "Join Channel",
      "auth.philHeading": "Engineering Principles",
      "auth.p1t": "Pure LKM Low Intrusion",
      "auth.p1b": "Never forces custom GKI kernel swaps. Everything runs inside .ko modules and rolls back cleanly by flashing stock boot.",
      "auth.p2t": "Auditable Code & Signing",
      "auth.p2b": "Full source, CI workflows, and pinned APK certificate SHA-256 are public for reproducible verification.",
      "auth.p3t": "Free & Ad-Free Forever",
      "auth.p3b": "Licensed under GPL-3.0 on top of KernelSU-Next with zero ads, telemetry, or paywalls.",
      "star.title": "Enjoy using HydraSU — consider leaving a GitHub Star",
      "star.desc": "Every Star encourages our maintainers to support newer GKI kernels, harden stealth checks, and ship updates faster.",
      "star.cta": "Star HydraSU on GitHub",
      "star.issue": "Report Issues / Feedback",
      "thk.kicker": "Credits & Acknowledgements",
      "thk.title": "Credits & Acknowledgements",
      "thk.desc": "HydraSU builds on the shoulders of upstream open-source projects, technical references, infrastructure providers, and community testers.",
      "thk.g1": "Upstream Projects & Technical References",
      "thk.ksu": "Original kernel-based Android root solution establishing LKM architecture, allowlist policy, App Profile, and Supercall UAPI.",
      "thk.ksun": "Direct upstream foundation providing modern manager UI, 8-target GKI DDK workflows, and SuSFS LKM integration.",
      "thk.folk": "Key technical reference for syscall-level path hiding and directory entry filtering.",
      "thk.7kimi": "Valuable reference for local browser-based console workflows without an installed manager app.",
      "thk.g2": "Community Group & Core Testers",
      "thk.testerRole": "Community Tester",
      "thk.f1": "Long-time early LKM and UI tester providing valuable device compatibility feedback.",
      "thk.f2": "Provided real-device detection samples and logs to refine Stealth Health Check and cleanup.",
      "thk.f3": "Continuous regression verification across feature updates and web console flows.",
      "thk.f4": "Repeated stress testing on newer GKI kernels and edge-case reporting.",
      "thk.f5": "Ongoing validation of module controls, launcher disguises, and daily usability.",
      "thk.g3": "Domain & Ecosystem Support",
      "thk.dnsheTitle": "DNSHE Domain Support",
      "thk.dnsheBody": "Thanks to the DNSHE project for providing the hydrasu.bot.cd domain under bot.cd for the official HydraSU website.",
      "thk.usersTitle": "Every Stargazer & Contributor",
      "thk.usersBody": "Every bug report, device test, pull request, and GitHub Star helps make HydraSU more reliable for everyone.",
      "don.kicker": "Support & Sponsorship",
      "don.title": "Support & Donations",
      "don.desc": "HydraSU is free and open-source under GPL-3.0. The best way to support us is giving a Star on GitHub and sharing hydrasu.bot.cd.",
      "don.freeBadge": "Free Support · Highest Impact",
      "don.starTitle": "Give HydraSU a Star on GitHub",
      "don.starDesc": "No paywalls or pro-only locks. Starring the repository boosts visibility for Android GKI developers and keeps the maintainers motivated.",
      "don.starNow": "Star on GitHub Now",
      "don.shareUrl": "Copy Website URL",
      "don.noteTitle": "Direct Sponsorship Policy",
      "don.noteBody": "To prevent impersonation scams, no unverified QR codes are posted here. For device loans, mirror nodes, or direct sponsorship, contact maintainers via @hydrasuzzz.",
      "don.contactTg": "Open @hydrasuzzz",
      "don.contribTitle": "Contribute Code, Tests, or Translations",
      "don.contribBody": "Pull Requests, language translations, and structured GitHub Issues with kernel/ksud logs are always welcome.",
      "don.upstreamHeading": "Consider Supporting Upstream Authors",
      "don.u1": "Support the original KernelSU author maintaining core Android kernel hooks.",
      "don.u2": "Support the KernelSU-Next core team maintaining upstream features and toolchains.",
      "don.visitSponsor": "Visit Sponsor Page",
      "footer.copy": "HydraSU Project · hydrasu.bot.cd (DNSHE) · GPL-3.0 Open Source · Star us on GitHub"
    }
  };

  var VALID_VIEWS = ["overview", "guide", "authors", "thanks", "donate"];
  var SUB_ANCHORS = ["features", "download", "architecture", "kmi", "roadmap", "faq"];

  var currentView = "overview";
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

  function updateNavIndicator() {
    var nav = document.getElementById("primary-nav");
    var ind = document.getElementById("nav-indicator");
    if (!nav || !ind) return;
    var active = nav.querySelector(".nav-tab.active");
    if (!active) {
      ind.style.opacity = "0";
      return;
    }
    ind.style.width = active.offsetWidth + "px";
    ind.style.transform = "translateX(" + active.offsetLeft + "px)";
    ind.style.opacity = "1";
  }

  function updateAllSegIndicators() {
    var segs = document.querySelectorAll(".segmented");
    for (var i = 0; i < segs.length; i++) {
      var seg = segs[i];
      var ind = seg.querySelector(".seg-indicator");
      var active = seg.querySelector(".seg-btn.active");
      if (!ind || !active || active.offsetWidth === 0) {
        if (ind) ind.style.opacity = "0";
        continue;
      }
      ind.style.width = active.offsetWidth + "px";
      ind.style.height = active.offsetHeight + "px";
      ind.style.transform = "translate3d(" + active.offsetLeft + "px, " + active.offsetTop + "px, 0)";
      ind.style.opacity = "1";
    }
  }

  function setView(viewName, options) {
    options = options || {};
    if (VALID_VIEWS.indexOf(viewName) === -1) viewName = "overview";
    currentView = viewName;

    var tabs = document.querySelectorAll(".nav-tab");
    for (var i = 0; i < tabs.length; i++) {
      var isActive = tabs[i].getAttribute("data-view") === viewName;
      tabs[i].classList.toggle("active", isActive);
    }

    var panels = document.querySelectorAll(".view-panel");
    for (var p = 0; p < panels.length; p++) {
      var panel = panels[p];
      var match = panel.getAttribute("data-panel") === viewName;
      panel.classList.remove("is-active");
      if (match) {
        void panel.offsetWidth;
        panel.classList.add("is-active");
      }
    }

    if (options.updateHash !== false) {
      try {
        history.replaceState(null, "", "#" + viewName);
      } catch (e) {}
    }

    if (options.scrollTop !== false && !options.scrollTarget) {
      window.scrollTo({ top: 0, behavior: options.instant ? "auto" : "smooth" });
    }

    if (options.scrollTarget) {
      var el = document.getElementById(options.scrollTarget);
      if (el) {
        setTimeout(function () {
          el.scrollIntoView({ behavior: "smooth" });
        }, 40);
      }
    }

    requestAnimationFrame(function () {
      updateNavIndicator();
      updateAllSegIndicators();
    });
  }

  function setGuideTab(target) {
    var guideBtns = document.querySelectorAll("[data-guide]");
    var guidePanels = document.querySelectorAll(".guide-panel");
    for (var j = 0; j < guideBtns.length; j++) {
      var isMe = guideBtns[j].getAttribute("data-guide") === target;
      guideBtns[j].classList.toggle("active", isMe);
      guideBtns[j].setAttribute("aria-selected", isMe ? "true" : "false");
    }
    for (var p = 0; p < guidePanels.length; p++) {
      var gp = guidePanels[p];
      var match = gp.id === "guide-" + target;
      gp.classList.remove("active");
      if (match) {
        void gp.offsetWidth;
        gp.classList.add("active");
      }
    }
    requestAnimationFrame(updateAllSegIndicators);
  }

  function applyLang(lang) {
    currentLang = lang;
    document.documentElement.lang = lang;
    document.documentElement.setAttribute("translate", lang === "en" ? "no" : "yes");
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
    requestAnimationFrame(function () {
      updateNavIndicator();
      updateAllSegIndicators();
    });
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

    var statRel = document.getElementById("stat-release");
    if (statRel) statRel.textContent = tag;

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

  function fetchJsonWithMirrors(apiPath, onSuccess) {
    var baseUrl = "https://api.github.com/" + apiPath;
    var endpoints = [
      baseUrl,
      "https://gh-proxy.com/" + baseUrl,
      "https://ghfast.top/" + baseUrl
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
          if (!onSuccess(json)) throw new Error("Invalid payload");
        })
        .catch(function () {
          if (timer) clearTimeout(timer);
          tryNext(idx + 1);
        });
    }

    tryNext(0);
  }

  function fetchLatestRelease() {
    fetchJsonWithMirrors("repos/" + REPO + "/releases/latest", function (json) {
      var parsed = parseReleasePayload(json);
      if (!parsed) return false;
      liveData = parsed;
      updateDownloadUI();
      return true;
    });
  }

  function fetchRepoStats() {
    fetchJsonWithMirrors("repos/" + REPO, function (json) {
      if (!json || typeof json.stargazers_count !== "number") return false;
      var hStar = document.getElementById("header-star-count");
      var sStar = document.getElementById("stat-stars");
      var sFork = document.getElementById("stat-forks");
      if (hStar) hStar.textContent = String(json.stargazers_count);
      if (sStar) sStar.textContent = String(json.stargazers_count);
      if (sFork && typeof json.forks_count === "number") sFork.textContent = String(json.forks_count);
      return true;
    });
  }

  function handleHashNavigation(instant) {
    var raw = (window.location.hash || "").replace(/^#/, "");
    if (!raw) {
      setView("overview", { updateHash: false, scrollTop: false, instant: instant });
      return;
    }
    if (VALID_VIEWS.indexOf(raw) !== -1) {
      setView(raw, { updateHash: false, instant: instant });
      return;
    }
    if (SUB_ANCHORS.indexOf(raw) !== -1) {
      setView("overview", { updateHash: false, scrollTarget: raw, instant: instant });
    }
  }

  function initInteractions() {
    var navTabs = document.querySelectorAll(".nav-tab[data-view]");
    for (var t = 0; t < navTabs.length; t++) {
      navTabs[t].addEventListener("click", function () {
        setView(this.getAttribute("data-view"));
      });
    }

    var gotoEls = document.querySelectorAll("[data-goto-view]");
    for (var x = 0; x < gotoEls.length; x++) {
      gotoEls[x].addEventListener("click", function (ev) {
        var v = this.getAttribute("data-goto-view");
        if (v) {
          ev.preventDefault();
          setView(v);
        }
      });
    }

    var mirrorBtns = document.querySelectorAll("[data-mirror]");
    for (var i = 0; i < mirrorBtns.length; i++) {
      mirrorBtns[i].addEventListener("click", function () {
        currentMirror = this.getAttribute("data-mirror") || "direct";
        for (var j = 0; j < mirrorBtns.length; j++) {
          mirrorBtns[j].classList.toggle("active", mirrorBtns[j] === this);
        }
        updateDownloadUI();
        requestAnimationFrame(updateAllSegIndicators);
      });
    }

    var guideBtns = document.querySelectorAll("[data-guide]");
    for (var g = 0; g < guideBtns.length; g++) {
      guideBtns[g].addEventListener("click", function () {
        setGuideTab(this.getAttribute("data-guide"));
      });
    }

    var copyBtns = document.querySelectorAll(".copy-btn");
    for (var c = 0; c < copyBtns.length; c++) {
      copyBtns[c].addEventListener("click", function () {
        var btn = this;
        var val = btn.getAttribute("data-copy") || "";
        var origKey = btn.getAttribute("data-i18n");
        var copiedText = currentLang === "en" ? I18N.en["common.copied"] : "已复制";
        function restore() {
          btn.textContent = copiedText;
          setTimeout(function () {
            btn.textContent = currentLang === "en" && origKey && I18N.en[origKey]
              ? I18N.en[origKey]
              : (zhCache[origKey] || "复制");
          }, 1500);
        }
        if (navigator.clipboard && navigator.clipboard.writeText) {
          navigator.clipboard.writeText(val).then(restore);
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

    window.addEventListener("hashchange", function () {
      handleHashNavigation(false);
    });

    window.addEventListener("resize", function () {
      updateNavIndicator();
      updateAllSegIndicators();
    });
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
  handleHashNavigation(true);
  requestAnimationFrame(function () {
    updateNavIndicator();
    updateAllSegIndicators();
  });
  fetchLatestRelease();
  fetchRepoStats();
})();
