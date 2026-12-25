# Benchmarking Methodology — MSUI Mobile vs Samsung One UI Home

Do **not** claim battery or RAM savings without measured numbers on the same SM-S916B/DS device under identical conditions.

## Metrics & Commands

### 1. Idle Memory (PSS / RSS)
Let the device sit idle on the home screen for 60 seconds after cold boot.
```bash
adb shell dumpsys meminfo dev.msui.mobile
adb shell dumpsys meminfo com.sec.android.app.launcher
```

### 2. Cold Launch Latency
```bash
adb shell am force-stop dev.msui.mobile
adb shell am start -W -n dev.msui.mobile/.MainActivity
```

### 3. CPU Activity & Background Wakeups
Reset stats, use normally for 24h on each launcher with similar brightness/network:
```bash
adb shell dumpsys batterystats --reset
# ...after test window...
adb shell dumpsys batterystats dev.msui.mobile > msui-batterystats.txt
adb shell dumpsys cpuinfo | grep -E "msui|launcher"
```

### 4. Frame Timing / Jank (Drawer Scrolling)
```bash
adb shell dumpsys gfxinfo dev.msui.mobile reset
# scroll app drawer 5 times
adb shell dumpsys gfxinfo dev.msui.mobile
```

### 5. Search Latency
Record `System.nanoTime()` around `NativeCore.searchApps(...)` in debug builds over the full installed package list and report p50 / p95 / p99 in milliseconds.
