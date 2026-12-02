#!/bin/bash
set -euo pipefail

serial="${1:?Pass an emulator serial, for example emulator-5554}"
case "$serial" in emulator-*) ;; *) echo "An emulator serial is required" >&2; exit 1 ;; esac
package=com.janlewski.kompas
runner="$package.test/androidx.test.runner.AndroidJUnitRunner"
test_class=app.kompas.data.db.RestoreProcessDeathTest

adb -s "$serial" install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
adb -s "$serial" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
for boundary in 0 1 2 3 4; do
    adb -s "$serial" shell am instrument -w -e class "$test_class#stageAndWaitForKill" -e crashBoundary "$boundary" "$runner" >/dev/null 2>&1 &
    instrumentation_pid=$!
    ready=false
    for attempt in {1..100}; do
        if [ "$(adb -s "$serial" shell run-as "$package" cat cache/restore-death-ready 2>/dev/null || true)" = "$boundary" ]; then
            ready=true
            break
        fi
        sleep 0.2
    done
    if [ "$ready" != true ]; then
        kill "$instrumentation_pid" 2>/dev/null || true
        echo "Boundary $boundary did not become ready" >&2
        exit 1
    fi
    adb -s "$serial" shell am force-stop "$package"
    wait "$instrumentation_pid" || true
    result=$(adb -s "$serial" shell am instrument -w -e class "$test_class#verifyAfterKill" -e crashBoundary "$boundary" "$runner")
    printf '%s\n' "$result"
    if [[ "$result" != *"OK (1 test)"* ]]; then exit 1; fi
done
