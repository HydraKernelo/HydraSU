#!/system/bin/sh
MODDIR=${0%/*}
echo "=== HydraSU Demo Module v1.0 ==="
echo "Module dir: $MODDIR"
echo "KSU=${KSU:-false} ASH_STANDALONE=${ASH_STANDALONE:-0}"
echo "--- Marker check ---"
if [ -f "$MODDIR/demo_secret/flag" ]; then
    echo "secret marker present: $(cat "$MODDIR/demo_secret/flag")"
else
    echo "secret marker missing"
fi
KSUD=/data/adb/ksu/bin/ksud
[ -x "$KSUD" ] || KSUD=/data/adb/ksud
if [ -x "$KSUD" ]; then
    echo "--- ksud susfs status ---"
    "$KSUD" susfs status 2>&1 || true
    echo "--- ksud kpm status ---"
    "$KSUD" kpm status 2>&1 || true
fi
