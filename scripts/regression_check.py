#!/usr/bin/env python3
"""HydraSU local regression verification suite (Phase 6 / v2.12+).

Covers:
1. Standalone Console v3.5 archive layout, LF endings, and `sh -n` syntax checks.
2. Live simulated CGI router smoke tests (ping, 403 auth reject, /status, /modules, /modweb shim, /rescue, /rescue/log).
3. Community Demo Module script syntax and manifest checks.
4. ELF64 `.kpm.info` positive & malformed negative boundary tests matching `userspace/ksud/src/kpm.rs`.
5. Manager EN/zh-rCN XML string parity, placeholder consistency, and `notify_release.py` compile check.
"""

from __future__ import annotations

import json
import os
import py_compile
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
STANDALONE_ZIP = REPO_ROOT / "manager" / "app" / "src" / "main" / "assets" / "modules" / "HydraSU_Standalone_Console_v3.7.zip"
DEMO_MODULE_DIR = REPO_ROOT / "community" / "demo-module"
RES_DIR = REPO_ROOT / "manager" / "app" / "src" / "main" / "res"
SRC_DIR = REPO_ROOT / "manager" / "app" / "src" / "main" / "java" / "com" / "rifsxd" / "ksunext"

SH_CANDIDATES = [
    shutil.which("sh"),
    r"C:\Users\Administrator\.workbuddy\binaries\PortableGit\versions\1.2.0\bin\sh.exe",
    r"C:\Program Files\Git\bin\sh.exe",
    "/bin/sh",
]


def find_sh() -> str:
    for cand in SH_CANDIDATES:
        if cand and Path(cand).is_file():
            return str(cand)
    raise RuntimeError("POSIX sh executable not found for syntax and CGI smoke checks")


def assert_lf_and_sh_syntax(sh_bin: str, label: str, content: bytes, tmp_dir: Path) -> None:
    assert b"\r\n" not in content, f"{label}: contains CRLF line endings"
    syntax_dir = tmp_dir / "syntax_chk"
    syntax_dir.mkdir(parents=True, exist_ok=True)
    target = syntax_dir / label.replace("/", "_")
    target.write_bytes(content)
    proc = subprocess.run([sh_bin, "-n", str(target)], text=True, capture_output=True)
    assert proc.returncode == 0, f"{label}: sh -n failed:\n{proc.stderr}"


def check_standalone_archive_and_cgi(sh_bin: str) -> None:
    assert STANDALONE_ZIP.is_file(), f"Missing Standalone Console archive: {STANDALONE_ZIP}"
    required = [
        "module.prop",
        "customize.sh",
        "gen_apps.sh",
        "parse_allowlist.sh",
        "service.sh",
        "uninstall.sh",
        "www/app.html",
        "www/index.html",
        "www/a/modbridge.js",
        "www/cgi-bin/hydra",
    ]
    sh_scripts = ["customize.sh", "gen_apps.sh", "parse_allowlist.sh", "service.sh", "uninstall.sh", "www/cgi-bin/hydra"]

    with zipfile.ZipFile(STANDALONE_ZIP, "r") as zf:
        names = set(zf.namelist())
        for req in required:
            assert req in names, f"Standalone zip missing required entry: {req}"

        prop_text = zf.read("module.prop").decode("utf-8")
        assert "version=v3.7" in prop_text, f"Expected version=v3.7 in module.prop, got:\n{prop_text}"

        with tempfile.TemporaryDirectory(prefix="hydra_reg_") as td:
            tmp_dir = Path(td)
            for script in sh_scripts:
                assert_lf_and_sh_syntax(sh_bin, script, zf.read(script), tmp_dir)

            # Prepare sandbox filesystem to smoke-test www/cgi-bin/hydra directly via sh
            hydra_dir = tmp_dir / "hydra"
            hydra_tmp = hydra_dir / ".tmp"
            mods_dir = tmp_dir / "modules"
            con_www = mods_dir / "hydrasu_standalone_console" / "www"
            demo_web = mods_dir / "demo_mod" / "webroot"
            bin_dir = tmp_dir / "bin"
            for d in (hydra_tmp, con_www, demo_web, bin_dir):
                d.mkdir(parents=True, exist_ok=True)

            token = "deadbeef0123456789abcdef01234567"
            (hydra_dir / "token").write_text(token + "\n", encoding="utf-8")
            (hydra_dir / "allow_uids").write_text("10123\n", encoding="utf-8")
            rescue_dir = hydra_dir / "rescue"
            rescue_dir.mkdir(parents=True, exist_ok=True)
            (rescue_dir / "last_rescue.log").write_text("rescue test ok\n", encoding="utf-8")
            (rescue_dir / "config.json").write_text('{"mode":"voldown_6x"}\n', encoding="utf-8")
            (con_www / "app.html").write_text("<html><head></head><body>Console</body></html>", encoding="utf-8")
            (mods_dir / "demo_mod" / "module.prop").write_text(
                "id=demo_mod\nname=Demo Module\nversion=v1.0\nauthor=HydraSU\ndescription=Test WebUI\n",
                encoding="utf-8",
            )
            (mods_dir / "demo_mod" / "hydra_card.json").write_text(
                json.dumps({
                    "schema": "hydrasu-card-v1",
                    "title": "Demo Card",
                    "subtitle": "CGI test card",
                    "statusCmd": "echo active",
                    "actions": [
                        {"label": "Check", "cmd": "echo card-ok"},
                        {"label": "Id", "cmd": "echo $KSU_MODULE"},
                    ],
                }),
                encoding="utf-8",
            )
            (demo_web / "index.html").write_text(
                "<!DOCTYPE html><html><head><title>Demo</title></head><body><h1>Demo</h1></body></html>",
                encoding="utf-8",
            )

            bb_shim = bin_dir / "busybox"
            bb_shim.write_text("#!/bin/sh\nexec \"$@\"\n", encoding="utf-8", newline="\n")
            os.chmod(bb_shim, 0o755)

            sh_path = Path(sh_bin).parent.as_posix()
            cgi_src = zf.read("www/cgi-bin/hydra").decode("utf-8")
            cgi_patched = (
                cgi_src
                .replace("PATH=/system/bin:/system/xbin:/vendor/bin:/data/adb/ksu/bin:$PATH",
                         f"PATH={bin_dir.as_posix()}:{sh_path}:/usr/bin:/bin")
                .replace("BB=/data/adb/ksu/bin/busybox", f"BB={bb_shim.as_posix()}")
                .replace("/data/adb/modules", mods_dir.as_posix())
                .replace("/data/adb/hydra", hydra_dir.as_posix())
            )
            cgi_file = tmp_dir / "hydra.cgi"
            cgi_file.write_text(cgi_patched, encoding="utf-8", newline="\n")

            def invoke_cgi(method: str, query_string: str = "", path_info: str = "") -> tuple[int, str, str]:
                env = os.environ.copy()
                env.update({
                    "REQUEST_METHOD": method,
                    "QUERY_STRING": query_string,
                    "PATH_INFO": path_info,
                    "CONTENT_LENGTH": "",
                })
                res = subprocess.run([sh_bin, str(cgi_file)], env=env, text=True, encoding="utf-8", capture_output=True)
                assert res.returncode == 0, f"CGI exited {res.returncode}: {res.stderr}"
                hdr, _, body = res.stdout.partition("\r\n\r\n")
                if not body and "\n\n" in res.stdout:
                    hdr, _, body = res.stdout.partition("\n\n")
                m = re.search(r"Status:\s*(\d+)", hdr)
                status = int(m.group(1)) if m else 0
                return status, hdr, body

            # 1. ping=1
            st, _, body = invoke_cgi("GET", query_string="ping=1")
            assert st == 200 and "pong v3.7" in body, f"ping failed: st={st}, body={body!r}"

            # 2. Invalid token -> 403
            st, _, body = invoke_cgi("GET", query_string="u=invalidtoken&api=/status")
            assert st == 403 and "AUTH FAIL" in body, f"auth fail mismatch: st={st}, body={body!r}"

            # 3. Valid /status
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/status")
            assert st == 200, f"/api/status failed: st={st}, body={body!r}"
            status_obj = json.loads(body)
            assert status_obj["root"] is True and status_obj["stealth"] is True and status_obj["port"] == 38214

            # 4. Valid /modules
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/modules")
            assert st == 200, f"/api/modules failed: st={st}, body={body!r}"
            mods = json.loads(body)
            assert any(m["id"] == "demo_mod" and m["web"] is True for m in mods), f"demo_mod missing in {mods}"

            # 5. Valid /modweb/<id>/index.html auto shim injection
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/modweb/demo_mod/index.html")
            assert st == 200, f"/api/modweb failed: st={st}, body={body!r}"
            for marker in ("window.__7K_BASE__", "window.__7K_MODULE__", "window.hydra", "/a/modbridge.js"):
                assert marker in body, f"/modweb HTML missing shim marker {marker}: {body!r}"

            # 6. Valid /rescue status fallback JSON
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/rescue")
            assert st == 200, f"/api/rescue failed: st={st}, body={body!r}"
            rescue_obj = json.loads(body)
            assert rescue_obj["ok"] is True and rescue_obj["has_log"] is True and rescue_obj["config_present"] is True

            # 7. Valid /rescue/log
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/rescue/log")
            assert st == 200, f"/api/rescue/log failed: st={st}, body={body!r}"
            log_obj = json.loads(body)
            assert log_obj["ok"] is True and "rescue test ok" in log_obj["log"]

            # 8. Valid /hydra/stealth
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/hydra/stealth")
            assert st == 200, f"/hydra/stealth failed: st={st}, body={body!r}"
            st_obj = json.loads(body)
            assert st_obj["ok"] is True and "unameHide" in st_obj and "activeScenario" in st_obj

            # 9. Valid /hydra/scenario
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/hydra/scenario&scenario=banking")
            assert st == 200, f"/hydra/scenario failed: st={st}, body={body!r}"
            sc_obj = json.loads(body)
            assert sc_obj["ok"] is True and sc_obj["scenario"] == "banking"
            assert (hydra_dir / "active_scenario").read_text(encoding="utf-8").strip() == "banking"

            # 10. Valid /hydra/cards
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/hydra/cards")
            assert st == 200, f"/hydra/cards failed: st={st}, body={body!r}"
            cards_obj = json.loads(body)
            assert cards_obj["ok"] is True and len(cards_obj["cards"]) == 1, f"cards mismatch: {cards_obj}"
            demo_card = cards_obj["cards"][0]
            assert demo_card["id"] == "demo_mod" and demo_card["title"] == "Demo Card" and demo_card["status"] == "active"
            assert len(demo_card["actions"]) == 2 and demo_card["actions"][0]["label"] == "Check"

            # 11. Valid /hydra/card/action (server-side lookup)
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/hydra/card/action&id=demo_mod&index=0")
            assert st == 200, f"/hydra/card/action failed: st={st}, body={body!r}"
            act_obj = json.loads(body)
            assert act_obj["ok"] is True and act_obj["out"] == "card-ok", f"action mismatch: {act_obj}"

            # 12. Invalid /hydra/card/action rejected
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/hydra/card/action&id=../bad&index=0")
            bad_obj = json.loads(body)
            assert bad_obj.get("ok") is False or "error" in bad_obj, f"bad id not rejected: {bad_obj}"
            st, _, body = invoke_cgi("GET", query_string=f"u={token}&api=/hydra/card/action&id=demo_mod&index=5")
            bad_idx = json.loads(body)
            assert bad_idx.get("ok") is False or "error" in bad_idx, f"bad index not rejected: {bad_idx}"

    print("[PASS] Standalone Console v3.7 syntax & live CGI smoke tests passed")


def check_demo_module(sh_bin: str) -> None:
    assert DEMO_MODULE_DIR.is_dir(), f"Missing demo module directory: {DEMO_MODULE_DIR}"
    for req in ("module.prop", "hydra_stealth.conf", "hydra_card.json", "customize.sh", "action.sh", "webroot/index.html", "README.md"):
        assert (DEMO_MODULE_DIR / req).is_file(), f"Missing demo module file: {req}"
    card_obj = json.loads((DEMO_MODULE_DIR / "hydra_card.json").read_text(encoding="utf-8"))
    for k in ("schema", "title", "subtitle", "actions"):
        assert k in card_obj, f"hydra_card.json missing {k}"
    with tempfile.TemporaryDirectory(prefix="hydra_demo_") as td:
        tmp_dir = Path(td)
        for sh_rel in ("customize.sh", "action.sh"):
            assert_lf_and_sh_syntax(sh_bin, sh_rel, (DEMO_MODULE_DIR / sh_rel).read_bytes(), tmp_dir)
    print("[PASS] Community demo-module manifest & shell syntax checks passed")


def build_synthetic_kpm(meta_pairs: dict[str, str], elf_class: int = 2, elf_data: int = 1, bad_shstrndx: bool = False) -> bytes:
    """Build minimal ELF64 payload mirroring `userspace/ksud/src/kpm.rs` parse_kpm_meta."""
    shstrtab = b"\x00.shstrtab\x00.kpm.info\x00"
    kpm_info = b"".join(f"{k}={v}\x00".encode("utf-8") for k, v in meta_pairs.items())

    ehdr_size = 64
    shstr_off = ehdr_size
    info_off = shstr_off + len(shstrtab)
    shoff = info_off + len(kpm_info)

    # ELF64 header (little-endian)
    e_ident = bytes([0x7F, ord("E"), ord("L"), ord("F"), elf_class, elf_data, 1]) + bytes(9)
    e_shnum = 3
    e_shstrndx = 99 if bad_shstrndx else 1
    ehdr = (
        e_ident
        + struct.pack("<HHIQQQIHHHHHH", 1, 183, 1, 0, 0, shoff, 0, ehdr_size, 0, 0, 64, e_shnum, e_shstrndx)
    )
    assert len(ehdr) == 64

    def shdr(sh_name: int, sh_type: int, sh_offset: int, sh_size: int) -> bytes:
        return struct.pack("<IIQQQQIIQQ", sh_name, sh_type, 0, 0, sh_offset, sh_size, 0, 0, 1, 0)

    sec0 = shdr(0, 0, 0, 0)
    sec1 = shdr(1, 3, shstr_off, len(shstrtab))  # .shstrtab
    sec2 = shdr(11, 1, info_off, len(kpm_info))  # .kpm.info
    return ehdr + shstrtab + kpm_info + sec0 + sec1 + sec2


def parse_kpm_meta_py(data: bytes) -> dict[str, str]:
    """Reference implementation matching `userspace/ksud/src/kpm.rs::parse_kpm_meta`."""
    if len(data) < 64:
        raise ValueError("File too small")
    if data[0:4] != b"\x7fELF":
        raise ValueError("Invalid ELF magic")
    if data[4] != 2:
        raise ValueError("Only ELF64 supported")
    if data[5] != 1:
        raise ValueError("Only little-endian supported")

    e_shoff = struct.unpack_from("<Q", data, 40)[0]
    e_shentsize, e_shnum, e_shstrndx = struct.unpack_from("<HHH", data, 58)
    if e_shentsize < 64 or e_shnum == 0:
        raise ValueError("Missing ELF section table")
    if e_shstrndx >= e_shnum:
        raise ValueError("Invalid e_shstrndx")

    shstr_hdr_off = e_shoff + e_shstrndx * e_shentsize
    shstr_off = struct.unpack_from("<Q", data, shstr_hdr_off + 24)[0]
    shstr_size = struct.unpack_from("<Q", data, shstr_hdr_off + 32)[0]
    if shstr_off + shstr_size > len(data):
        raise ValueError("Invalid .shstrtab bounds")
    shstr = data[shstr_off:shstr_off + shstr_size]

    meta: dict[str, str] = {}
    found = False
    for idx in range(e_shnum):
        hdr_off = e_shoff + idx * e_shentsize
        if hdr_off + 64 > len(data):
            break
        sh_name_off = struct.unpack_from("<I", data, hdr_off)[0]
        end = shstr.find(b"\x00", sh_name_off)
        name = shstr[sh_name_off:(len(shstr) if end == -1 else end)].decode("utf-8", errors="ignore")
        if name == ".kpm.info":
            sec_off = struct.unpack_from("<Q", data, hdr_off + 24)[0]
            sec_size = struct.unpack_from("<Q", data, hdr_off + 32)[0]
            if sec_off + sec_size > len(data):
                raise ValueError("Invalid .kpm.info bounds")
            found = True
            for raw in data[sec_off:sec_off + sec_size].split(b"\x00"):
                entry = raw.decode("utf-8", errors="ignore").strip()
                if "=" in entry:
                    k, v = entry.split("=", 1)
                    meta[k.strip()] = v.strip()
    if not found:
        raise ValueError("Missing .kpm.info section")
    return meta


def check_kpm_elf64_contract() -> None:
    expected = {
        "name": "hydra_demo_kpm",
        "version": "0.1.0",
        "author": "HydraSU",
        "license": "GPL-2.0",
        "description": "Regression KPM sample",
        "args": "mode=stealth",
    }
    good_kpm = build_synthetic_kpm(expected)
    parsed = parse_kpm_meta_py(good_kpm)
    assert parsed == expected, f"KPM metadata mismatch: {parsed} != {expected}"

    neg_cases = [
        ("truncated", good_kpm[:32]),
        ("bad_magic", b"NOPE" + good_kpm[4:]),
        ("elf32", build_synthetic_kpm(expected, elf_class=1)),
        ("big_endian", build_synthetic_kpm(expected, elf_data=2)),
        ("bad_shstrndx", build_synthetic_kpm(expected, bad_shstrndx=True)),
    ]
    for label, payload in neg_cases:
        try:
            parse_kpm_meta_py(payload)
        except ValueError:
            continue
        raise AssertionError(f"Negative KPM case {label} unexpectedly succeeded")
    print("[PASS] KPM ELF64 .kpm.info parser positive & boundary checks passed")


def check_i18n_and_scripts() -> None:
    en_root = ET.parse(RES_DIR / "values" / "strings.xml").getroot()
    zh_root = ET.parse(RES_DIR / "values-zh-rCN" / "strings.xml").getroot()
    en = {el.attrib["name"]: "".join(el.itertext()) for el in en_root.findall("string")}
    zh = {el.attrib["name"]: "".join(el.itertext()) for el in zh_root.findall("string")}

    for fname in ("HydraFeatureScreen.kt", "HydraCommunityExt.kt", "HydraStealthCenter.kt", "HydraRescueCard.kt", "Module.kt", "Template.kt"):
        text = (SRC_DIR / "ui" / "screen" / fname).read_text(encoding="utf-8")
        for key in set(re.findall(r"R\.string\.([a-zA-Z0-9_]+)", text)):
            assert key in en and key in zh, f"{fname}: missing R.string.{key}"
            en_ph = sorted(re.findall(r"%(?:\d+\$)?[sdf]", en[key]))
            zh_ph = sorted(re.findall(r"%(?:\d+\$)?[sdf]", zh[key]))
            assert en_ph == zh_ph, f"Placeholder mismatch for {key}: {en_ph} vs {zh_ph}"

    for fname in ("Install.kt", "Flash.kt"):
        text = (SRC_DIR / "ui" / "screen" / fname).read_text(encoding="utf-8")
        for key in set(re.findall(r"R\.string\.(hydra_rescue_[a-zA-Z0-9_]+)", text)):
            assert key in en and key in zh, f"{fname}: missing R.string.{key}"
            en_ph = sorted(re.findall(r"%(?:\d+\$)?[sdf]", en[key]))
            zh_ph = sorted(re.findall(r"%(?:\d+\$)?[sdf]", zh[key]))
            assert en_ph == zh_ph, f"Placeholder mismatch for {key}: {en_ph} vs {zh_ph}"

    en_names = [el.attrib["name"] for el in en_root.findall("string")]
    zh_names = [el.attrib["name"] for el in zh_root.findall("string")]
    assert len(en_names) == len(set(en_names)), "Duplicate keys in values/strings.xml"
    assert len(zh_names) == len(set(zh_names)), "Duplicate keys in values-zh-rCN/strings.xml"

    py_compile.compile(str(REPO_ROOT / "scripts" / "notify_release.py"), doraise=True)
    print("[PASS] Bilingual XML parity & notify_release.py compile checks passed")


def check_v213_rescue_shield() -> None:
    feat_h = (REPO_ROOT / "uapi" / "feature.h").read_text(encoding="utf-8")
    assert "KSU_FEATURE_HYDRA_RESCUE = 10006" in feat_h, "Missing KSU_FEATURE_HYDRA_RESCUE = 10006"

    boot_event_c = (REPO_ROOT / "kernel" / "runtime" / "boot_event.c").read_text(encoding="utf-8")
    post_fs_body = boot_event_c.split("void on_post_fs_data(void)", 1)[1].split("extern void ext4_unregister_sysfs", 1)[0]
    boot_done_body = boot_event_c.split("void on_boot_completed(void)", 1)[1]
    assert "ksu_stop_input_hook_runtime();" not in post_fs_body, "on_post_fs_data must not stop input hook"
    assert "ksu_stop_input_hook_runtime();" in boot_done_body, "on_boot_completed must stop input hook"

    ksud_int_c = (REPO_ROOT / "kernel" / "runtime" / "ksud_integration.c").read_text(encoding="utf-8")
    inp_body = ksud_int_c.split("int ksu_handle_input_handle_event(", 1)[1].split("bool ksu_is_fastbootd_requested(", 1)[0]
    safe_body = ksud_int_c.split("bool ksu_is_safe_mode()", 1)[1].split("static void", 1)[0]
    assert "ksu_stop_input_hook_runtime" not in inp_body, "input handler must not stop hook at 3 presses"
    assert "ksu_stop_input_hook_runtime" not in safe_body, "ksu_is_safe_mode must not stop hook early"
    assert "u64 ksu_get_hydra_rescue_state(void)" in ksud_int_c
    assert "int ksu_set_hydra_rescue_mode(u64 val)" in ksud_int_c

    init_c = (REPO_ROOT / "kernel" / "core" / "init.c").read_text(encoding="utf-8")
    assert "ksu_register_feature_handler(&hydra_rescue_handler);" in init_c
    assert "ksu_unregister_feature_handler(KSU_FEATURE_HYDRA_RESCUE);" in init_c

    rescue_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "rescue.rs").read_text(encoding="utf-8")
    for token in ("pub fn backup_slots", "pub fn export_pc_bundle", "pub fn restore_auto", "pub fn run_watcher", "BLKGETSIZE64", "ANDROID!"):
        assert token in rescue_rs, f"rescue.rs missing {token}"
    assert "mod rescue;" in (REPO_ROOT / "userspace" / "ksud" / "src" / "main.rs").read_text(encoding="utf-8")
    assert "HydraRescue = 10006" in (REPO_ROOT / "userspace" / "ksud" / "src" / "feature_id.rs").read_text(encoding="utf-8")
    assert "crate::rescue::backup_slots(true, false)" in (REPO_ROOT / "userspace" / "ksud" / "src" / "boot_patch.rs").read_text(encoding="utf-8")
    assert "crate::rescue::on_post_fs_data_check();" in (REPO_ROOT / "userspace" / "ksud" / "src" / "init_event.rs").read_text(encoding="utf-8")
    assert "crate::rescue::on_boot_completed();" in (REPO_ROOT / "userspace" / "ksud" / "src" / "init_event.rs").read_text(encoding="utf-8")
    assert "Commands::Rescue" in (REPO_ROOT / "userspace" / "ksud" / "src" / "cli.rs").read_text(encoding="utf-8")

    # Ensure no invalid Kotlin \$ escape in KsuCli.kt
    ksu_cli = (SRC_DIR / "ui" / "util" / "KsuCli.kt").read_text(encoding="utf-8")
    assert r'\$' not in ksu_cli, r"Found illegal Kotlin \$ escape in KsuCli.kt"
    print("[PASS] v2.13 Hydra Rescue Shield kernel/ksud/UI contract checks passed")


def check_v214_features() -> None:
    scenario_kt = SRC_DIR / "ui" / "screen" / "HydraScenarioCard.kt"
    assert scenario_kt.is_file(), "Missing HydraScenarioCard.kt"
    feat_kt = (SRC_DIR / "ui" / "screen" / "HydraFeatureScreen.kt").read_text(encoding="utf-8")
    assert "HydraScenarioStealthCard(" in feat_kt, "HydraFeatureScreen must wire HydraScenarioStealthCard"

    backup_kt = (SRC_DIR / "ui" / "screen" / "BackupRestore.kt").read_text(encoding="utf-8")
    for token in ("backupHydraConfigToUri", "restoreHydraConfigFromUri", "hydrasu-config-bundle-v1", "SHA-256"):
        assert token in backup_kt, f"BackupRestore.kt missing {token}"
    assert "! -name 'token'" in backup_kt, "BackupRestore.kt must exclude token safely with ! -name 'token'"

    parasite_kt = (SRC_DIR / "ParasiteService.kt").read_text(encoding="utf-8")
    for route in ('"/api/rescue"', '"/api/rescue/backup"', '"/api/rescue/log"'):
        assert route in parasite_kt, f"ParasiteService.kt missing {route}"

    ksud_yml = (REPO_ROOT / ".github" / "workflows" / "ksud.yml").read_text(encoding="utf-8")
    assert "continue-on-error: ${{ inputs.os == 'macos-latest' }}" in ksud_yml, "ksud.yml missing macOS continue-on-error"
    print("[PASS] v2.14 scenario presets, config bundle, dual console & CI hardening checks passed")


def check_v215_fixes() -> None:
    feat_kt = (SRC_DIR / "ui" / "screen" / "HydraFeatureScreen.kt").read_text(encoding="utf-8")
    for token in ("enum class HydraCategory", "HydraCategory.STEALTH", "HydraCategory.CONTROL", "HydraCategory.RESCUE", "HydraCategory.EXT", "ensureHydraToken()"):
        assert token in feat_kt, f"HydraFeatureScreen.kt missing {token}"

    rescue_kt = (SRC_DIR / "ui" / "screen" / "HydraRescueCard.kt").read_text(encoding="utf-8")
    assert rescue_kt.count("containerColor = Color.Transparent") >= 2, "HydraRescueCard SwitchItems must use transparent containerColor"

    pathhide_c = (REPO_ROOT / "kernel" / "feature" / "pathhide.c").read_text(encoding="utf-8")
    assert pathhide_c.count("static long __nocfi hydra_") == 4, "pathhide.c must mark all 4 handlers __nocfi"
    assert "susfs_guard_lkm" in pathhide_c, "pathhide.c must guard against susfs_guard_lkm collision"

    susfsd_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "susfsd.rs").read_text(encoding="utf-8")
    for token in ("ksucalls::lookup_symbols", "FeatureId::HydraPathhide", "FeatureId::AvcSpoof"):
        assert token in susfsd_rs, f"susfsd.rs missing {token}"

    init_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "init_event.rs").read_text(encoding="utf-8")
    assert "pub fn on_post_fs_data_soft_reboot()" in init_rs
    soft_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "soft_reboot.rs").read_text(encoding="utf-8")
    assert "on_post_fs_data_soft_reboot()" in soft_rs

    settings_kt = (SRC_DIR / "ui" / "screen" / "Settings.kt").read_text(encoding="utf-8")
    assert "showSusfsLoadSheet = false\n                        selectSusfsKmiDialog.show()" in settings_kt

    ksu_cli = (SRC_DIR / "ui" / "util" / "KsuCli.kt").read_text(encoding="utf-8")
    assert "withNewRootShell(globalMnt = true)" in ksu_cli
    assert "nohup" in ksu_cli and "soft-reboot" in ksu_cli
    print("[PASS] v2.15 categorized UI, SUSFS load freeze & soft-reboot hang checks passed")


def check_v216_magica_beta() -> None:
    cargo_toml = (REPO_ROOT / "userspace" / "ksud" / "Cargo.toml").read_text(encoding="utf-8")
    assert 'adb_client = { git = "https://github.com/KernelSU2/adb_client" }' in cargo_toml

    magica_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "magica.rs").read_text(encoding="utf-8")
    for token in ("fn enable_adb_root", "pub fn disable_adb_root", "pub fn run(port: u16, package_name: &str, allow_shell: bool)"):
        assert token in magica_rs, f"magica.rs missing {token}"

    main_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "main.rs").read_text(encoding="utf-8")
    assert "mod magica;" in main_rs

    cli_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "cli.rs").read_text(encoding="utf-8")
    for token in ("magica: Option<u16>", "post_magica: bool", "crate::magica::run", "crate::magica::disable_adb_root"):
        assert token in cli_rs, f"cli.rs missing {token}"

    logging_h = (REPO_ROOT / "manager" / "app" / "src" / "main" / "cpp" / "logging.h").read_text(encoding="utf-8")
    assert "#include <string>" not in logging_h, "logging.h must not include <string> with -DANDROID_STL=none"

    jni_cc = (REPO_ROOT / "manager" / "app" / "src" / "main" / "cpp" / "jni.cc").read_text(encoding="utf-8")
    assert "Java_com_rifsxd_ksunext_magica_AppZygotePreload_forkDontCareAndExecKsud" in jni_cc

    magica_dir = SRC_DIR / "magica"
    for jf in ("AppZygotePreload.java", "MagicaService.java", "BootCompletedReceiver.java"):
        assert (magica_dir / jf).is_file(), f"Missing {jf}"

    manifest = (REPO_ROOT / "manager" / "app" / "src" / "main" / "AndroidManifest.xml").read_text(encoding="utf-8")
    for token in (
        'android:zygotePreloadName="com.rifsxd.ksunext.magica.AppZygotePreload"',
        'android:name=".magica.MagicaService"',
        'android:useAppZygote="true"',
        'android:isolatedProcess="true"',
        'android:name=".magica.BootCompletedReceiver"',
        'android:enabled="false"',
    ):
        assert token in manifest, f"AndroidManifest.xml missing {token}"

    proguard = (REPO_ROOT / "manager" / "app" / "proguard-rules.pro").read_text(encoding="utf-8")
    assert "-keep class com.rifsxd.ksunext.magica.** { *; }" in proguard

    magica_kt = (SRC_DIR / "ui" / "screen" / "HydraMagicaCard.kt").read_text(encoding="utf-8")
    assert "fun HydraMagicaBetaCard(" in magica_kt
    feat_kt = (SRC_DIR / "ui" / "screen" / "HydraFeatureScreen.kt").read_text(encoding="utf-8")
    assert "HydraMagicaBetaCard(" in feat_kt
    home_kt = (SRC_DIR / "ui" / "screen" / "Home.kt").read_text(encoding="utf-8")
    assert "getSELinuxStatusRaw()" in home_kt
    assert "canInstallKernelUpdate && hydraLkmNeedsUpdate" in home_kt
    assert "Natives.isLateLoadMode && reason != \"soft-reboot\"" in home_kt

    new_keys = (
        "home_jailbreak", "jailbreak_timeout", "jailbreak_reboot_warning",
        "settings_auto_jailbreak", "settings_auto_jailbreak_summary",
        "hydra_magica_title", "hydra_magica_desc", "hydra_magica_btn",
        "hydra_magica_running", "hydra_magica_confirm_title", "hydra_magica_confirm_msg",
        "hydra_magica_need_permissive", "hydra_magica_already_active", "hydra_magica_non_gki",
        "hydra_magica_cli_copy", "hydra_magica_cli_copied",
        "hydra_magica_home_title", "hydra_magica_home_desc",
    )
    for res_dir in ("values", "values-zh-rCN"):
        xml_txt = (REPO_ROOT / "manager" / "app" / "src" / "main" / "res" / res_dir / "strings.xml").read_text(encoding="utf-8")
        for key in new_keys:
            m = re.search(rf'name="{key}">(.*?)</string>', xml_txt, re.S)
            assert m, f"Missing string {key} in {res_dir}/strings.xml"
            val = m.group(1)
            assert "!" not in val and "！" not in val, f"Exclamation mark found in {res_dir}/{key}: {val}"

    print("[PASS] v2.16 upstream Magica Beta late-load checks passed")


def check_v217_fixes() -> None:
    main_act = (SRC_DIR / "ui" / "MainActivity.kt").read_text(encoding="utf-8")
    assert "popUpTo(NavGraphs.root)" not in main_act, "MainActivity must not popUpTo(NavGraphs.root) without .startRoute"
    assert "navController.popBackStack(startRoute, inclusive = false)" in main_act

    for rel in (
        "KernelSUApplication.kt",
        "ParasiteService.kt",
        "ui/screen/HydraFeatureScreen.kt",
        "ui/screen/HydraStealthCenter.kt",
    ):
        txt = (SRC_DIR / rel).read_text(encoding="utf-8")
        assert not re.search(
            r'getSharedPreferences\(\s*"parasite"[^)]*\)\.getBoolean\(\s*"enabled"\s*,\s*true\s*\)',
            txt,
        ), f"{rel} still defaults parasite enabled=true"
    app_kt = (SRC_DIR / "KernelSUApplication.kt").read_text(encoding="utf-8")
    assert "if (parasiteEnabled && !silent)" in app_kt

    rescue_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "rescue.rs").read_text(encoding="utf-8")
    assert "if !dry_run && ksucalls::is_late_load()" in rescue_rs

    rescue_kt = (SRC_DIR / "ui" / "screen" / "HydraRescueCard.kt").read_text(encoding="utf-8")
    assert "hydra_rescue_lateload_notice" in rescue_kt
    for res_dir in ("values", "values-zh-rCN"):
        xml_txt = (REPO_ROOT / "manager" / "app" / "src" / "main" / "res" / res_dir / "strings.xml").read_text(encoding="utf-8")
        m = re.search(r'name="hydra_rescue_lateload_notice">(.*?)</string>', xml_txt, re.S)
        assert m, f"Missing hydra_rescue_lateload_notice in {res_dir}/strings.xml"
        assert "!" not in m.group(1) and "！" not in m.group(1)

    print("[PASS] v2.17 backstack fix, browser console default OFF & jailbreak rescue guard checks passed")


def check_v218_features() -> None:
    selinux_c = (REPO_ROOT / "kernel" / "feature" / "selinux_hide.c").read_text(encoding="utf-8")
    assert "int ret = READ_ONCE(orig_sel_open_handle_status)(inode, filp);\n    if (ret)\n        return ret;" in selinux_c

    boot_patch_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "boot_patch.rs").read_text(encoding="utf-8")
    assert "version.0 == 5 && version.1 >= 10 || version.0 > 5" in boot_patch_rs

    soft_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "soft_reboot.rs").read_text(encoding="utf-8")
    assert "crashrecovery.rescue_boot_count" in soft_rs
    assert "rustix::fs::sync();" in soft_rs

    late_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "late_load.rs").read_text(encoding="utf-8")
    for tok in ("/data/adb/hydra/late_load.log", "susfsd::load_if_autoload_enabled()", "susfsd::init_stealth_on_boot()"):
        assert tok in late_rs, f"late_load.rs missing {tok}"

    main_act = (SRC_DIR / "ui" / "MainActivity.kt").read_text(encoding="utf-8")
    assert "360f * 6" not in main_act, "MainActivity still has old spinning splash"
    assert "isScrolling: MutableState<Boolean>" in main_act

    lg = (SRC_DIR / "ui" / "liquid" / "LiquidGlass.kt").read_text(encoding="utf-8")
    assert "isScrolling" in lg
    assert "0xFF6CC8FF" not in lg

    assert (SRC_DIR / "ui" / "screen" / "HydraAppAuditCard.kt").is_file()
    assert (SRC_DIR / "ui" / "screen" / "HydraModExtCard.kt").is_file()
    feat_kt = (SRC_DIR / "ui" / "screen" / "HydraFeatureScreen.kt").read_text(encoding="utf-8")
    assert "HydraAppAuditCard(" in feat_kt and "HydraModuleExtensionsCard(" in feat_kt

    parasite_kt = (SRC_DIR / "ParasiteService.kt").read_text(encoding="utf-8")
    assert '"/api/hydra/stealth"' in parasite_kt and '"/api/hydra/scenario"' in parasite_kt

    new_keys = (
        "hydra_magica_log_btn", "hydra_magica_log_title", "hydra_magica_log_empty",
        "hydra_magica_log_copy", "hydra_magica_log_copied",
        "hydra_jailbreak_soft_reboot_title", "hydra_jailbreak_soft_reboot_desc", "hydra_jailbreak_soft_reboot_btn",
        "hydra_audit_title", "hydra_audit_desc", "hydra_audit_pick_btn", "hydra_audit_pick_title",
        "hydra_audit_search_hint", "hydra_audit_score",
        "hydra_audit_chk_not_root", "hydra_audit_chk_umount", "hydra_audit_chk_kernel",
        "hydra_audit_chk_susfs", "hydra_audit_chk_selinux", "hydra_audit_chk_tmp",
        "hydra_audit_fix_btn", "hydra_audit_fix_ok", "hydra_audit_fix_fail",
        "hydra_ext_cards_title", "hydra_ext_cards_desc", "hydra_ext_action_ok", "hydra_ext_action_fail",
    )
    for res_dir in ("values", "values-zh-rCN"):
        xml_txt = (REPO_ROOT / "manager" / "app" / "src" / "main" / "res" / res_dir / "strings.xml").read_text(encoding="utf-8")
        for key in new_keys:
            m = re.search(rf'name="{key}">(.*?)</string>', xml_txt, re.S)
            assert m, f"Missing {key} in {res_dir}/strings.xml"
            assert "!" not in m.group(1) and "！" not in m.group(1)

    print("[PASS] v2.18 upstream patches, minimalist splash, late-load loop, app audit, ext cards & console v3.6 checks passed")


def check_v219_features() -> None:
    # PR #4141
    selinux_c = (REPO_ROOT / "kernel" / "feature" / "selinux_hide.c").read_text(encoding="utf-8")
    for tok in (
        "static int hook_selinux_write(",
        "READ_ONCE(orig_context_write)",
        "READ_ONCE(orig_access_write)",
        "READ_ONCE(orig_sel_open_handle_status)",
    ):
        assert tok in selinux_c, f"selinux_hide.c missing {tok}"
    assert "orig_context_write = NULL;" not in selinux_c
    assert "orig_access_write = NULL;" not in selinux_c
    assert "orig_sel_open_handle_status = NULL;" not in selinux_c

    # PR #4137
    mod_rs = (REPO_ROOT / "userspace" / "ksud" / "src" / "module.rs").read_text(encoding="utf-8")
    for tok in ("fn ensure_module_dir(", "pub fn init_module_dirs()", "O_NOFOLLOW", "0o755"):
        assert tok in mod_rs, f"module.rs missing {tok}"
    assert "crate::module::init_module_dirs();" in (REPO_ROOT / "userspace" / "ksud" / "src" / "init_event.rs").read_text(encoding="utf-8")
    assert "crate::module::init_module_dirs();" in (REPO_ROOT / "userspace" / "ksud" / "src" / "late_load.rs").read_text(encoding="utf-8")

    # PR #4133
    webui_kt = (SRC_DIR / "ui" / "webui" / "WebUIActivity.kt").read_text(encoding="utf-8")
    for tok in ("RETAIN_BRIDGE_WRAPPERS", "addDocumentStartJavaScript", "DOCUMENT_START_SCRIPT"):
        assert tok in webui_kt, f"WebUIActivity.kt missing {tok}"

    # Direction 2: Quick Settings Quiet Tile + Batch Per-App Audit v2
    assert (SRC_DIR / "HydraQuietTileService.kt").is_file()
    assert (RES_DIR / "drawable" / "ic_hydra_quiet_tile.xml").is_file()
    manifest = (REPO_ROOT / "manager" / "app" / "src" / "main" / "AndroidManifest.xml").read_text(encoding="utf-8")
    assert 'android:name=".HydraQuietTileService"' in manifest
    assert "android.permission.BIND_QUICK_SETTINGS_TILE" in manifest
    proguard = (REPO_ROOT / "manager" / "app" / "proguard-rules.pro").read_text(encoding="utf-8")
    assert "-keep class com.rifsxd.ksunext.HydraQuietTileService { *; }" in proguard

    audit_kt = (SRC_DIR / "ui" / "screen" / "HydraAppAuditCard.kt").read_text(encoding="utf-8")
    for tok in ("SENSITIVE_PKG_KEYWORDS", "runBatchSensitiveAudit", "buildBatchAuditReport", "copyHydraText"):
        assert tok in audit_kt, f"HydraAppAuditCard.kt missing {tok}"

    # Direction 3: Declarative card validator, dual console v3.7, community docs
    ext_kt = (SRC_DIR / "ui" / "screen" / "HydraModExtCard.kt").read_text(encoding="utf-8")
    assert "parseHydraCardJson" in ext_kt and "showValidator" in ext_kt

    parasite_kt = (SRC_DIR / "ParasiteService.kt").read_text(encoding="utf-8")
    for tok in ('"/api/hydra/cards"', '"/api/hydra/card/action"', '.put("version", "2.19")'):
        assert tok in parasite_kt, f"ParasiteService.kt missing {tok}"

    matrix = json.loads((REPO_ROOT / "community" / "device-matrix.json").read_text(encoding="utf-8"))
    assert matrix["matrixVersion"] == "2.19" and matrix["consoleVersion"] == "v3.7"
    guide = (REPO_ROOT / "community" / "hydra-module-guide.md").read_text(encoding="utf-8")
    assert "hydrasu-card-v1" in guide and "v3.7" in guide

    new_keys = (
        "hydra_quiet_tile_label", "hydra_quiet_tile_on", "hydra_quiet_tile_off", "hydra_quiet_tile_unavailable",
        "hydra_audit_batch_btn", "hydra_audit_batch_running", "hydra_audit_batch_summary",
        "hydra_audit_batch_empty", "hydra_audit_batch_global_warn", "hydra_audit_batch_fix_btn",
        "hydra_audit_batch_fix_done", "hydra_audit_copy_report", "hydra_audit_report_copied",
        "hydra_ext_cards_empty", "hydra_ext_validate_btn", "hydra_ext_validate_title",
        "hydra_ext_validate_pass", "hydra_ext_validate_fail", "hydra_ext_validate_sample",
    )
    for res_dir in ("values", "values-zh-rCN"):
        xml_txt = (RES_DIR / res_dir / "strings.xml").read_text(encoding="utf-8")
        for key in new_keys:
            m = re.search(rf'name="{key}">(.*?)</string>', xml_txt, re.S)
            assert m, f"Missing {key} in {res_dir}/strings.xml"
            assert "!" not in m.group(1) and "！" not in m.group(1)

    print("[PASS] v2.19 upstream patches, quiet tile, batch audit v2, card validator & console v3.7 checks passed")


def main() -> int:
    sh_bin = find_sh()
    check_standalone_archive_and_cgi(sh_bin)
    check_demo_module(sh_bin)
    check_kpm_elf64_contract()
    check_i18n_and_scripts()
    check_v213_rescue_shield()
    check_v214_features()
    check_v215_fixes()
    check_v216_magica_beta()
    check_v217_fixes()
    check_v218_features()
    check_v219_features()
    print("\nALL HYDRASU REGRESSION CHECKS PASSED")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
