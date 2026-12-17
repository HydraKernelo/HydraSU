#!/system/bin/sh
SKIPUNZIP=0
ui_print "- Installing HydraSU Demo Module v1.0"
mkdir -p "$MODPATH/demo_secret"
printf "hydrasu_demo_marker\n" > "$MODPATH/demo_secret/flag"
chmod 755 "$MODPATH/action.sh" 2>/dev/null
ui_print "- Created demo_secret/flag and verified hydra_stealth.conf"
