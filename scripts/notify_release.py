#!/usr/bin/env python3
"""Broadcast HydraSU release notifications to Telegram Channel and NapCatQQ groups.

Pure Python 3 standard library implementation (zero third-party dependencies).
Supports GitHub Actions automation and local one-command release dispatch.
"""

from __future__ import annotations

import argparse
import hashlib
import html
import ipaddress
import json
import os
import re
import shutil
import ssl
import subprocess
import sys
import tempfile
import urllib.error
import urllib.parse
import urllib.request
import uuid
import zipfile
from dataclasses import dataclass
from pathlib import Path
from typing import Any

MAX_TG_DOC_BYTES = 49 * 1024 * 1024
MAX_TG_CAPTION_CHARS = 1024
MAX_TG_MESSAGE_CHARS = 4096
GITHUB_REPO_URL = "https://github.com/HydraKernelo/HydraSU"
DEFAULT_RELEASE_URL = f"{GITHUB_REPO_URL}/releases"
DEFAULT_WEBSITE_URL = "https://hydrasu.bot.cd/"
TRUTHY_VALUES = {"1", "true", "yes", "on"}


@dataclass(frozen=True)
class ApkInfo:
    path: Path
    name: str
    size_bytes: int
    size_mb: str
    sha256: str


def _configure_stdio() -> None:
    for stream in (sys.stdout, sys.stderr):
        reconfigure = getattr(stream, "reconfigure", None)
        if callable(reconfigure):
            try:
                reconfigure(encoding="utf-8", errors="replace")
            except Exception:
                pass


def is_truthy(value: str | None) -> bool:
    return (value or "").strip().lower() in TRUTHY_VALUES


def redact_secrets(text: str, secrets: list[str]) -> str:
    redacted = text
    for secret in secrets:
        if secret:
            redacted = redacted.replace(secret, "***")
            encoded = urllib.parse.quote(secret, safe="")
            if encoded and encoded != secret:
                redacted = redacted.replace(encoded, "***")
    return redacted


def load_env_file(explicit_path: str | None, repo_root: Path) -> Path | None:
    candidates: list[Path] = []
    if explicit_path:
        path = Path(explicit_path)
        if not path.is_file():
            raise FileNotFoundError(f"Env file not found: {path}")
        candidates.append(path)
    else:
        candidates.extend([
            repo_root / "scripts" / ".env.notify.local",
            repo_root / ".env.notify.local",
        ])

    target = next((p for p in candidates if p.is_file()), None)
    if target is None:
        return None

    for raw_line in target.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("export "):
            line = line[len("export "):].strip()
        if "=" not in line:
            continue
        key, val = line.split("=", 1)
        key = key.strip()
        val = val.strip()
        if len(val) >= 2 and ((val[0] == val[-1] == '"') or (val[0] == val[-1] == "'")):
            val = val[1:-1]
        if key and key not in os.environ:
            os.environ[key] = val
    return target


def resolve_version(cli_version: str | None, repo_root: Path) -> str:
    if cli_version and cli_version.strip():
        return cli_version.strip().lstrip("vV")
    version_file = repo_root / "VERSION"
    if version_file.is_file():
        content = version_file.read_text(encoding="utf-8").strip()
        if content:
            return content.lstrip("vV")
    ref_name = os.environ.get("GITHUB_REF_NAME", "").strip()
    if ref_name:
        return ref_name.lstrip("vV")
    return "unknown"


def resolve_notes(notes: str | None, notes_file: str | None) -> str:
    if notes and notes.strip():
        return notes.strip()
    if notes_file:
        path = Path(notes_file)
        if path.is_file():
            return path.read_text(encoding="utf-8").strip()
    return ""


def inspect_apk(apk_arg: str | None) -> ApkInfo | None:
    if not apk_arg:
        return None
    path = Path(apk_arg)
    if not path.is_file():
        raise FileNotFoundError(f"APK file not found: {path}")
    digest = hashlib.sha256()
    size = 0
    with path.open("rb") as fh:
        while True:
            chunk = fh.read(1024 * 1024)
            if not chunk:
                break
            digest.update(chunk)
            size += len(chunk)
    return ApkInfo(
        path=path,
        name=path.name,
        size_bytes=size,
        size_mb=f"{size / (1024 * 1024):.2f} MB",
        sha256=digest.hexdigest(),
    )


def _is_loopback_url(url: str) -> bool:
    host = (urllib.parse.urlsplit(url).hostname or "").strip().lower()
    if host in {"localhost", "::1"}:
        return True
    try:
        return ipaddress.ip_address(host).is_loopback
    except ValueError:
        return False


def build_opener(url: str, proxy_url: str | None = None) -> urllib.request.OpenerDirector:
    if _is_loopback_url(url):
        return urllib.request.build_opener(urllib.request.ProxyHandler({}))
    if proxy_url:
        return urllib.request.build_opener(
            urllib.request.ProxyHandler({"http": proxy_url, "https": proxy_url})
        )
    return urllib.request.build_opener()


def get_env_alias(*names: str) -> str:
    for name in names:
        val = os.environ.get(name, "").strip()
        if val:
            return val
    return ""


def resolve_onebot_config() -> tuple[str, str, str]:
    http_url = get_env_alias("NAPCAT_HTTP_URL", "ONEBOT_HTTP_URL", "SNOWLUMA_HTTP_URL").rstrip("/")
    raw_groups = get_env_alias("NAPCAT_GROUP_IDS", "ONEBOT_GROUP_IDS", "SNOWLUMA_GROUP_IDS")
    access_token = get_env_alias("NAPCAT_ACCESS_TOKEN", "ONEBOT_ACCESS_TOKEN", "SNOWLUMA_ACCESS_TOKEN")
    return http_url, raw_groups, access_token


def _collect_secrets() -> list[str]:
    candidates = [
        os.environ.get("TG_BOT_TOKEN", "").strip(),
        os.environ.get("NAPCAT_ACCESS_TOKEN", "").strip(),
        os.environ.get("ONEBOT_ACCESS_TOKEN", "").strip(),
        os.environ.get("SNOWLUMA_ACCESS_TOKEN", "").strip(),
    ]
    return [s for s in dict.fromkeys(candidates) if s]


def _curl_json_request(
    url: str,
    data: bytes | None,
    headers: dict[str, str],
    proxy_url: str | None,
    timeout: int,
    secrets: list[str],
    method: str,
) -> str:
    curl_bin = shutil.which("curl.exe") or shutil.which("curl")
    if not curl_bin:
        raise RuntimeError("curl executable not found for Windows TLS fallback")

    cmd: list[str] = [curl_bin, "-sS", "--max-time", str(timeout), "-X", method]
    if proxy_url:
        cmd.extend(["-x", proxy_url])
    for k, v in headers.items():
        cmd.extend(["-H", f"{k}: {v}"])

    with tempfile.TemporaryDirectory(prefix="hydra_curl_") as td:
        if data is not None:
            body_path = Path(td) / "body.bin"
            body_path.write_bytes(data)
            cmd.extend(["--data-binary", f"@{body_path}"])
        cmd.append(url)
        proc = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
        if proc.returncode != 0:
            err = redact_secrets((proc.stderr or proc.stdout).strip()[:300], secrets)
            raise RuntimeError(f"curl fallback failed (rc={proc.returncode}): {err}")
        return proc.stdout


def http_json_request(
    url: str,
    data: bytes | None,
    headers: dict[str, str],
    proxy_url: str | None,
    timeout: int,
    secrets: list[str],
    method: str = "POST",
) -> dict[str, Any]:
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    opener = build_opener(url, proxy_url)
    try:
        with opener.open(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
    except urllib.error.HTTPError as exc:
        body = ""
        try:
            body = exc.read().decode("utf-8", errors="replace")
        except Exception:
            pass
        safe_body = redact_secrets(body.strip()[:300], secrets)
        raise RuntimeError(f"HTTP {exc.code} from endpoint ({safe_body})") from None
    except urllib.error.URLError as exc:
        if os.name == "nt" and isinstance(exc.reason, ssl.SSLCertVerificationError):
            raw = _curl_json_request(url, data, headers, proxy_url, timeout, secrets, method)
        else:
            safe_reason = redact_secrets(str(exc.reason), secrets)
            raise RuntimeError(f"Request error: {safe_reason}") from None

    try:
        parsed = json.loads(raw)
    except json.JSONDecodeError:
        safe_raw = redact_secrets(raw.strip()[:200], secrets)
        raise RuntimeError(f"Invalid JSON response: {safe_raw}") from None
    if not isinstance(parsed, dict):
        raise RuntimeError("Unexpected non-object JSON response")
    return parsed


def build_tg_keyboard(website_url: str, release_url: str) -> dict[str, Any]:
    return {
        "inline_keyboard": [
            [
                {"text": "官网", "url": website_url},
                {"text": "下载", "url": release_url},
            ],
        ]
    }


def _render_tg_html(
    version: str,
    apk: ApkInfo | None,
    notes_raw: str,
    release_url: str,
    website_url: str,
    oversize_apk: bool = False,
) -> str:
    lines: list[str] = [f"<b>HydraSU v{html.escape(version)} 更新</b>"]
    if notes_raw:
        lines.extend(["", "<b>更新内容</b>", html.escape(notes_raw)])
    if apk is not None and oversize_apk:
        lines.append("\n<i>安装包超过 49 MiB，请通过下方下载链接获取</i>")
    lines.extend([
        "",
        (
            f'官网：<a href="{html.escape(website_url, quote=True)}">{html.escape(website_url)}</a>\n'
            f'下载：<a href="{html.escape(release_url, quote=True)}">{html.escape(release_url)}</a>'
        ),
    ])
    return "\n".join(lines)


def build_tg_text(
    version: str,
    apk: ApkInfo | None,
    notes: str,
    release_url: str,
    website_url: str,
    max_chars: int,
    oversize_apk: bool = False,
) -> str:
    candidate = notes.strip()
    rendered = _render_tg_html(version, apk, candidate, release_url, website_url, oversize_apk)
    if len(rendered) <= max_chars:
        return rendered

    if candidate:
        lo, hi = 0, len(candidate)
        best = _render_tg_html(version, apk, "", release_url, website_url, oversize_apk)
        while lo <= hi:
            mid = (lo + hi) // 2
            snippet = candidate[:mid].rstrip()
            if snippet and mid < len(candidate):
                snippet = f"{snippet}..."
            attempt = _render_tg_html(version, apk, snippet, release_url, website_url, oversize_apk)
            if len(attempt) <= max_chars:
                best = attempt
                lo = mid + 1
            else:
                hi = mid - 1
        rendered = best

    if len(rendered) > max_chars:
        return _render_tg_html(version, apk, "", release_url, website_url, oversize_apk)[:max_chars]
    return rendered


def build_qq_text(
    version: str,
    apk: ApkInfo | None,
    notes: str,
    release_url: str,
    website_url: str,
) -> str:
    lines: list[str] = [f"HydraSU v{version} 更新"]
    if notes.strip():
        lines.extend(["", "更新内容：", notes.strip()])
    lines.extend([
        "",
        f"官网：{website_url}",
        f"下载：{release_url}",
    ])
    return "\n".join(lines)


def encode_multipart_form(
    fields: list[tuple[str, str]],
    file_field: tuple[str, str, bytes, str],
) -> tuple[bytes, str]:
    boundary = f"----HydraSUBoundary{uuid.uuid4().hex}"
    chunks: list[bytes] = []
    for name, value in fields:
        chunks.append(
            (
                f"--{boundary}\r\n"
                f'Content-Disposition: form-data; name="{name}"\r\n\r\n'
                f"{value}\r\n"
            ).encode("utf-8")
        )

    field_name, filename, payload, content_type = file_field
    safe_filename = filename.replace('"', "")
    chunks.append(
        (
            f"--{boundary}\r\n"
            f'Content-Disposition: form-data; name="{field_name}"; filename="{safe_filename}"\r\n'
            f"Content-Type: {content_type}\r\n\r\n"
        ).encode("utf-8")
    )
    chunks.append(payload)
    chunks.append(f"\r\n--{boundary}--\r\n".encode("utf-8"))
    return b"".join(chunks), f"multipart/form-data; boundary={boundary}"


def parse_tg_chat_ids(raw_chats: str) -> list[str]:
    return [tok.strip() for tok in re.split(r"[,;\s]+", raw_chats) if tok.strip()]


def send_telegram(
    version: str,
    apk: ApkInfo | None,
    notes: str,
    release_url: str,
    website_url: str,
    api_base: str,
    strict: bool,
    secrets: list[str],
) -> bool:
    token = os.environ.get("TG_BOT_TOKEN", "").strip()
    raw_chats = os.environ.get("TG_CHANNEL_ID", "").strip()
    thread_id = os.environ.get("TG_THREAD_ID", "").strip()
    proxy_url = os.environ.get("TG_PROXY", "").strip() or None

    chat_ids = parse_tg_chat_ids(raw_chats)
    if not token or not chat_ids:
        msg = "Telegram skipped: TG_BOT_TOKEN or TG_CHANNEL_ID not configured."
        if strict:
            raise RuntimeError(msg)
        print(msg)
        return False

    base = api_base.rstrip("/")
    keyboard = build_tg_keyboard(website_url, release_url)
    keyboard_json = json.dumps(keyboard, ensure_ascii=False)

    attach_doc = apk is not None and apk.size_bytes <= MAX_TG_DOC_BYTES
    oversize_apk = apk is not None and apk.size_bytes > MAX_TG_DOC_BYTES
    cached_file_id: str | None = None
    failures: list[str] = []

    for chat_id in chat_ids:
        try:
            if attach_doc and apk is not None:
                caption = build_tg_text(
                    version,
                    apk,
                    notes,
                    release_url,
                    website_url,
                    MAX_TG_CAPTION_CHARS,
                    oversize_apk=False,
                )
                if cached_file_id:
                    payload_doc: dict[str, Any] = {
                        "chat_id": chat_id,
                        "document": cached_file_id,
                        "caption": caption,
                        "parse_mode": "HTML",
                        "reply_markup": keyboard,
                    }
                    if thread_id:
                        payload_doc["message_thread_id"] = int(thread_id)
                    body = json.dumps(payload_doc, ensure_ascii=False).encode("utf-8")
                    endpoint = f"{base}/bot{token}/sendDocument"
                    headers = {"Content-Type": "application/json"}
                    timeout = 60
                    mode = "sendDocument(file_id)"
                else:
                    fields: list[tuple[str, str]] = [
                        ("chat_id", chat_id),
                        ("parse_mode", "HTML"),
                        ("caption", caption),
                        ("reply_markup", keyboard_json),
                    ]
                    if thread_id:
                        fields.append(("message_thread_id", str(int(thread_id))))
                    body, content_type = encode_multipart_form(
                        fields,
                        (
                            "document",
                            apk.name,
                            apk.path.read_bytes(),
                            "application/vnd.android.package-archive",
                        ),
                    )
                    endpoint = f"{base}/bot{token}/sendDocument"
                    headers = {"Content-Type": content_type}
                    timeout = 180
                    mode = "sendDocument"
            else:
                text = build_tg_text(
                    version,
                    apk,
                    notes,
                    release_url,
                    website_url,
                    MAX_TG_MESSAGE_CHARS,
                    oversize_apk=oversize_apk,
                )
                payload: dict[str, Any] = {
                    "chat_id": chat_id,
                    "text": text,
                    "parse_mode": "HTML",
                    "disable_web_page_preview": True,
                    "reply_markup": keyboard,
                }
                if thread_id:
                    payload["message_thread_id"] = int(thread_id)
                body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
                endpoint = f"{base}/bot{token}/sendMessage"
                headers = {"Content-Type": "application/json"}
                timeout = 30
                mode = "sendMessage"

            resp = http_json_request(endpoint, body, headers, proxy_url, timeout, secrets, method="POST")
            if resp.get("ok") is not True:
                desc = redact_secrets(str(resp.get("description", resp)), secrets)
                raise RuntimeError(f"Telegram API rejected request: {desc}")

            if attach_doc and not cached_file_id:
                result_obj = resp.get("result") or {}
                doc_obj = result_obj.get("document") or {}
                fid = doc_obj.get("file_id")
                if isinstance(fid, str) and fid:
                    cached_file_id = fid

            print(f"Telegram notification delivered to {chat_id} via {mode}.")
        except Exception as exc:
            err_msg = redact_secrets(f"{chat_id}: {exc}", secrets)
            failures.append(err_msg)
            print(f"Telegram delivery failed for {err_msg}", file=sys.stderr)

    if failures and len(failures) == len(chat_ids):
        raise RuntimeError(f"All Telegram targets failed: {'; '.join(failures)}")
    if failures:
        raise RuntimeError(f"Partial Telegram failure: {'; '.join(failures)}")
    return True


def parse_group_ids(raw_groups: str) -> list[int]:
    tokens = [tok.strip() for tok in re.split(r"[,;\s]+", raw_groups) if tok.strip()]
    group_ids: list[int] = []
    for tok in tokens:
        group_ids.append(int(tok))
    return group_ids


def _assert_onebot_ok(resp: dict[str, Any], action: str, secrets: list[str]) -> None:
    retcode = resp.get("retcode")
    status = str(resp.get("status", "")).lower()
    if retcode == 0 or (retcode is None and status == "ok"):
        return
    msg = redact_secrets(str(resp.get("message") or resp.get("wording") or resp), secrets)
    raise RuntimeError(f"OneBot {action} failed (retcode={retcode}): {msg}")


def _build_onebot_headers(access_token: str) -> dict[str, str]:
    headers: dict[str, str] = {"Content-Type": "application/json"}
    if access_token:
        headers["Authorization"] = f"Bearer {access_token}"
    return headers


def check_connectivity(targets: str, api_base: str, strict: bool, secrets: list[str]) -> int:
    exit_code = 0
    if targets in {"all", "tg"}:
        token = os.environ.get("TG_BOT_TOKEN", "").strip()
        proxy_url = os.environ.get("TG_PROXY", "").strip() or None
        if not token:
            msg = "Telegram skipped: TG_BOT_TOKEN not configured."
            if strict:
                print(msg, file=sys.stderr)
                exit_code = 1
            else:
                print(msg)
        else:
            try:
                base = api_base.rstrip("/")
                resp = http_json_request(f"{base}/bot{token}/getMe", None, {}, proxy_url, 20, secrets, method="GET")
                if resp.get("ok") is not True:
                    raise RuntimeError(f"Telegram getMe rejected: {redact_secrets(str(resp), secrets)}")
                res = resp.get("result") or {}
                print(f"Telegram Bot OK: @{res.get('username', 'unknown')} ({res.get('first_name', '')})")
                raw_chats = os.environ.get("TG_CHANNEL_ID", "").strip()
                for cid in parse_tg_chat_ids(raw_chats):
                    try:
                        q = urllib.parse.urlencode({"chat_id": cid})
                        cresp = http_json_request(f"{base}/bot{token}/getChat?{q}", None, {}, proxy_url, 15, secrets, method="GET")
                        if cresp.get("ok") is True:
                            cres = cresp.get("result") or {}
                            print(f"  Chat {cid}: OK ({cres.get('type', '?')}, title={cres.get('title', '')})")
                        else:
                            print(f"  Chat {cid}: FAIL ({redact_secrets(str(cresp.get('description', cresp)), secrets)})")
                    except Exception as cexc:
                        print(f"  Chat {cid}: ERROR ({redact_secrets(str(cexc), secrets)})")
            except Exception as exc:
                print(redact_secrets(f"Telegram check error: {exc}", secrets), file=sys.stderr)
                exit_code = 1

    if targets in {"all", "qq"}:
        http_url, raw_groups, access_token = resolve_onebot_config()
        if not http_url or not raw_groups:
            msg = "OneBot/QQ skipped: HTTP URL or GROUP_IDS not configured."
            if strict:
                print(msg, file=sys.stderr)
                exit_code = 1
            else:
                print(msg)
        else:
            try:
                headers = _build_onebot_headers(access_token)
                login_resp = http_json_request(f"{http_url}/get_login_info", b"{}", headers, None, 15, secrets, method="POST")
                _assert_onebot_ok(login_resp, "get_login_info", secrets)
                ldata = login_resp.get("data") or {}
                print(f"OneBot/QQ Login OK: {ldata.get('nickname', 'unknown')} (UIN {ldata.get('user_id', 'unknown')})")

                group_resp = http_json_request(f"{http_url}/get_group_list", b"{}", headers, None, 15, secrets, method="POST")
                _assert_onebot_ok(group_resp, "get_group_list", secrets)
                glist = group_resp.get("data") or []
                by_id = {str(g.get("group_id")): g for g in glist if isinstance(g, dict)}
                for gid in parse_group_ids(raw_groups):
                    info = by_id.get(str(gid))
                    if info is not None:
                        print(f"  Group {gid}: OK ({info.get('group_name', '')}, members={info.get('member_count', '?')})")
                    else:
                        print(f"  Group {gid}: NOT FOUND in joined groups")
            except Exception as exc:
                print(redact_secrets(f"OneBot/QQ check error: {exc}", secrets), file=sys.stderr)
                exit_code = 1

    return exit_code


def send_napcat_qq(
    version: str,
    apk: ApkInfo | None,
    notes: str,
    release_url: str,
    website_url: str,
    upload_file: bool,
    zip_for_qq: bool,
    qq_file_url: str | None,
    strict: bool,
    secrets: list[str],
) -> bool:
    http_url, raw_groups, access_token = resolve_onebot_config()

    if not http_url or not raw_groups:
        msg = "NapCatQQ skipped: NAPCAT_HTTP_URL or NAPCAT_GROUP_IDS not configured."
        if strict:
            raise RuntimeError(msg)
        print(msg)
        return False

    group_ids = parse_group_ids(raw_groups)
    if not group_ids:
        msg = "NapCatQQ skipped: NAPCAT_GROUP_IDS contains no valid group IDs."
        if strict:
            raise RuntimeError(msg)
        print(msg)
        return False

    headers = _build_onebot_headers(access_token)
    qq_text = build_qq_text(version, apk, notes, release_url, website_url)
    message_segments = [{"type": "text", "data": {"text": qq_text}}]
    should_upload = upload_file and bool(qq_file_url or apk is not None)

    with tempfile.TemporaryDirectory(prefix="hydrasu_qq_") as tmp_dir:
        upload_spec: str | None = None
        upload_name: str | None = None

        if should_upload:
            if qq_file_url:
                upload_spec = qq_file_url.strip()
                upload_name = apk.name if apk is not None else Path(urllib.parse.urlsplit(upload_spec).path).name or f"HydraSU_{version}.apk"
            elif apk is not None:
                if zip_for_qq:
                    zip_path = Path(tmp_dir) / f"{apk.path.stem}.zip"
                    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
                        zf.write(apk.path, arcname=apk.name)
                    upload_spec = str(zip_path.resolve())
                    upload_name = zip_path.name
                else:
                    upload_spec = str(apk.path.resolve())
                    upload_name = apk.name

        for gid in group_ids:
            msg_body = json.dumps({"group_id": gid, "message": message_segments}, ensure_ascii=False).encode("utf-8")
            msg_resp = http_json_request(
                f"{http_url}/send_group_msg",
                msg_body,
                headers,
                None,
                30,
                secrets,
                method="POST",
            )
            _assert_onebot_ok(msg_resp, f"send_group_msg({gid})", secrets)
            print(f"OneBot/QQ message delivered to group {gid}.")

            if should_upload and upload_spec and upload_name:
                up_body = json.dumps(
                    {"group_id": gid, "file": upload_spec, "name": upload_name},
                    ensure_ascii=False,
                ).encode("utf-8")
                up_resp = http_json_request(
                    f"{http_url}/upload_group_file",
                    up_body,
                    headers,
                    None,
                    180,
                    secrets,
                    method="POST",
                )
                _assert_onebot_ok(up_resp, f"upload_group_file({gid})", secrets)
                print(f"OneBot/QQ file '{upload_name}' uploaded to group {gid}.")

    return True


def send_qq_group_notice(content: str, strict: bool, secrets: list[str]) -> bool:
    http_url, raw_groups, access_token = resolve_onebot_config()
    if not http_url or not raw_groups:
        msg = "OneBot/QQ notice skipped: HTTP URL or GROUP_IDS not configured."
        if strict:
            raise RuntimeError(msg)
        print(msg)
        return False

    group_ids = parse_group_ids(raw_groups)
    if not group_ids:
        msg = "OneBot/QQ notice skipped: GROUP_IDS contains no valid group IDs."
        if strict:
            raise RuntimeError(msg)
        print(msg)
        return False

    if not content.strip():
        raise RuntimeError("QQ group notice content cannot be empty.")

    headers = _build_onebot_headers(access_token)
    for gid in group_ids:
        payload = json.dumps({"group_id": gid, "content": content.strip()}, ensure_ascii=False).encode("utf-8")
        last_err: Exception | None = None
        delivered = False
        for action in ("_send_group_notice", "send_group_notice"):
            try:
                resp = http_json_request(f"{http_url}/{action}", payload, headers, None, 30, secrets, method="POST")
                _assert_onebot_ok(resp, f"{action}({gid})", secrets)
                print(f"OneBot/QQ group notice published to group {gid} via /{action}.")
                delivered = True
                break
            except Exception as exc:
                last_err = exc
                err_s = str(exc)
                if action == "_send_group_notice" and (
                    "HTTP 404" in err_s
                    or "retcode=1404" in err_s
                    or "not found" in err_s.lower()
                    or "unsupported" in err_s.lower()
                ):
                    continue
                raise
        if not delivered and last_err is not None:
            raise last_err
    return True


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Send HydraSU release notifications to Telegram Channel and NapCatQQ groups."
    )
    parser.add_argument("--env-file", help="Path to local env file with notification secrets.")
    parser.add_argument("--version", help="Release version string (defaults to VERSION file or GITHUB_REF_NAME).")
    parser.add_argument("--apk", help="Path to release APK artifact.")
    parser.add_argument("--notes", help="Release changelog text.")
    parser.add_argument("--notes-file", help="Path to file containing release changelog text.")
    parser.add_argument("--release-url", default=DEFAULT_RELEASE_URL, help="GitHub Release URL.")
    parser.add_argument("--website-url", default=DEFAULT_WEBSITE_URL, help="Official HydraSU website URL.")
    parser.add_argument(
        "--targets",
        choices=["all", "tg", "qq"],
        default="all",
        help="Target channels to notify (default: all).",
    )
    parser.add_argument(
        "--upload-qq-file",
        action="store_true",
        help="Also call NapCatQQ upload_group_file after sending group message.",
    )
    parser.add_argument(
        "--zip-for-qq",
        action="store_true",
        help="Wrap local APK in a temporary .zip archive before QQ group file upload.",
    )
    parser.add_argument(
        "--qq-file-url",
        help="HTTP URL for remote NapCatQQ instance to download and upload into the group.",
    )
    parser.add_argument(
        "--tg-api-base",
        help="Override Telegram Bot API base URL (default: TG_API_BASE or https://api.telegram.org).",
    )
    parser.add_argument(
        "--strict",
        action="store_true",
        help="Fail with non-zero exit code if a selected target has missing credentials.",
    )
    parser.add_argument(
        "--qq-notice",
        action="store_true",
        help="Publish --notes / --notes-file as a QQ group announcement via /_send_group_notice (with /send_group_notice fallback).",
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="Verify Telegram Bot and OneBot/SnowLuma/NapCatQQ HTTP connectivity without posting messages.",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Render Telegram HTML, inline keyboard JSON, and QQ text without sending requests.",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    _configure_stdio()
    args = parse_args(argv)
    repo_root = Path(__file__).resolve().parent.parent

    try:
        loaded_env = load_env_file(args.env_file, repo_root)
        version = resolve_version(args.version, repo_root)
        notes = resolve_notes(args.notes, args.notes_file)
        apk = inspect_apk(args.apk)
    except Exception as exc:
        print(f"Configuration error: {exc}", file=sys.stderr)
        return 2

    upload_qq_file = args.upload_qq_file or is_truthy(os.environ.get("NAPCAT_UPLOAD_FILE"))
    zip_for_qq = args.zip_for_qq or is_truthy(os.environ.get("NAPCAT_ZIP_FOR_QQ"))
    tg_api_base = (args.tg_api_base or os.environ.get("TG_API_BASE") or "https://api.telegram.org").strip()

    secrets = _collect_secrets()

    if args.check:
        return check_connectivity(args.targets, tg_api_base, args.strict, secrets)

    if args.qq_notice:
        if args.dry_run:
            print("=== HydraSU QQ Group Notice Dry Run ===")
            print(notes)
            return 0
        try:
            send_qq_group_notice(notes, args.strict, secrets)
            return 0
        except Exception as exc:
            print(redact_secrets(f"OneBot/QQ notice error: {exc}", secrets), file=sys.stderr)
            return 1

    if args.dry_run:
        oversize_apk = apk is not None and apk.size_bytes > MAX_TG_DOC_BYTES
        max_chars = MAX_TG_CAPTION_CHARS if (apk is not None and not oversize_apk) else MAX_TG_MESSAGE_CHARS
        tg_text = build_tg_text(
            version,
            apk,
            notes,
            args.release_url,
            args.website_url,
            max_chars,
            oversize_apk=oversize_apk,
        )
        tg_keyboard = build_tg_keyboard(args.website_url, args.release_url)
        qq_text = build_qq_text(version, apk, notes, args.release_url, args.website_url)

        print("=== HydraSU Notification Dry Run ===")
        if loaded_env is not None:
            print(f"Env file: {loaded_env}")
        print(f"Version: v{version}")
        if apk is not None:
            print(f"APK: {apk.name} | {apk.size_mb} ({apk.size_bytes} bytes)")
            print(f"SHA-256: {apk.sha256}")
        else:
            print("APK: none")
        print(f"\n--- Telegram HTML ({len(tg_text)} / {max_chars} chars) ---")
        print(tg_text)
        print("\n--- Telegram Inline Keyboard JSON ---")
        print(json.dumps(tg_keyboard, ensure_ascii=False, indent=2))
        print("\n--- NapCatQQ Text ---")
        print(qq_text)
        print(
            f"\n--- QQ File Upload Config ---\n"
            f"upload={upload_qq_file}, zip_for_qq={zip_for_qq}, qq_file_url={args.qq_file_url or 'local'}"
        )
        return 0

    exit_code = 0
    if args.targets in {"all", "tg"}:
        try:
            send_telegram(
                version=version,
                apk=apk,
                notes=notes,
                release_url=args.release_url,
                website_url=args.website_url,
                api_base=tg_api_base,
                strict=args.strict,
                secrets=secrets,
            )
        except Exception as exc:
            print(redact_secrets(f"Telegram delivery error: {exc}", secrets), file=sys.stderr)
            exit_code = 1

    if args.targets in {"all", "qq"}:
        try:
            send_napcat_qq(
                version=version,
                apk=apk,
                notes=notes,
                release_url=args.release_url,
                website_url=args.website_url,
                upload_file=upload_qq_file,
                zip_for_qq=zip_for_qq,
                qq_file_url=args.qq_file_url,
                strict=args.strict,
                secrets=secrets,
            )
        except Exception as exc:
            print(redact_secrets(f"NapCatQQ delivery error: {exc}", secrets), file=sys.stderr)
            exit_code = 1

    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())
