# HydraSU Demo Module (`hydrasu_demo_module`)

Official minimal reference module for HydraSU module authors and emulator verification.

## Included Files
- `module.prop`: Standard KernelSU / Magisk metadata (`id`, `name`, `version`, `versionCode`).
- `hydra_stealth.conf`: Optional declarative stealth manifest parsed automatically by `ksud susfs auto-adapt`:
  - `require_hide_mounts=true`
  - `hide_paths=...`
  - `hide_path_loops=...`
  - `hide_maps=...`
  - Standard KSU/Magisk managers simply ignore this file; disabling or uninstalling the module automatically removes managed rules in HydraSU.
- `customize.sh`: Creates `$MODPATH/demo_secret/flag` to verify path hiding and installs `action.sh`.
- `action.sh`: Runs diagnostic output (`ksud susfs status` and `ksud kpm status`) from either native Manager UI or browser consoles.
- `webroot/index.html`: Zero-SDK WebUI using standard `window.ksu` (`exec`, `toast`, `moduleInfo`) while reading optional `window.hydra` injected automatically by Parasite Workbench and Standalone Console v3.4.
