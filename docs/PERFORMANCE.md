# Performance review for 0.6.0-alpha.3

## Baseline

Five separate JDK 17 processes per tab count on the same Mac. Use `bash scripts/session_bench.sh ed7febb HEAD` in a clone containing both revisions. Each run decodes a plain session once, warms up for 2,000 iterations and averages another 10,000. Median values below measure only session decoding. They cannot establish browser launch speed.

| Saved URLs | First decode before / after, µs | Warm decode before / after, µs |
| --- | --- | --- |
| 1 | 46.333 / 43.750 | 0.577 / 0.662 |
| 10 | 162.667 / 157.209 | 3.543 / 3.258 |

The warm one-tab measurement got slower. The ten-tab measurement improved. The absolute differences are small and may be noise.

## Device protocol

The Android performance workflow builds two disposable packages from the same fixture source on one emulator. It uses the alpha.2 baseline and current revision. Read the uploaded performance.json for five cold process launches, resumes, UI callback timing, three-second app CPU time, app process PSS and twenty switches per ten-tab run. The starting session is synthetic and restored in memory. A one-tab run has no switch latency. The callback estimate measures two animation callbacks, not page readiness. WebView renderer costs can be in another process. Missing results mean unknown.

The test app checks a single live WebView on restore and exercises a static article, password field, video element, pinned tab, site exception and simulated capture and transfer flags. The article wake test checks a nonzero scroll offset. Test actual calls, editing, transfers, network loss, kill and relaunch, restore off and private exit on devices before sign-off. The synthetic fixture does not establish those behaviours. Android retains the 12-tab limit.

For Mac and Windows, use clean test profiles on the same machine and power plan for each version. Repeat one, ten and twenty tabs five times where supported. Record process launch to first usable controls, warm resume, idle process memory, CPU, GPU and battery over an equal interval. Alternate between the same pages twenty times and record median and worst latency. Verify settings support and active-site exclusions against the actual engine. Keep hardware acceleration under the platform and engine defaults. There are no measured desktop runtime, GPU or battery results yet.

## Safety and limits

Android Memory Saver starts off. Timeouts are checked while Reddy is in the foreground. Only a simple static article without navigation history, editing, frames, scripts, capture or transfer indicators can be released. Reddy checks the tab identity and activity again before release. Unknown states stay awake. Reloading the URL can require a network connection. Site changes can shift the restored scroll position. Android Energy Saver skips automatic thumbnail work, reduces motion and checks less often. The desktop session option suppresses thumbnail requests only.

Desktop performance settings and task manager appear only if enabled by CEF. Reddy does not force background renderer eviction or claim independent control over Chromium sleep timeouts, site exceptions or startup restoration.
