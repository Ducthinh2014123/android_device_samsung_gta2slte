# Game Space for gta2slte

This is a small platform-signed privileged launcher for LineageOS 18.1 on the
SM-T385. It deliberately does not share Android's system UID. Its only
privileged operation is writing one validated profile value to `Settings.Global`.

## Runtime layout

* `ActivityManager` detects the foreground game using Android's game category,
  `FLAG_IS_GAME`, and the Minecraft package fallback already used by this ROM.
* `OomAdjuster` schedules one delayed reclaim after game launch. It selects only
  cached user processes and asks `CachedAppOptimizer` to compact them; it does
  not force-stop apps or kill the game.
* `GameModePolicy` reads current `MemAvailable`, total RAM, CPU count, and the
  selected profile, then calls the small Rust policy library. The reclaim work
  is bounded and skipped if telemetry is invalid or the game is no longer top.
* The existing SystemUI banner is the automatic on-screen game indicator.
  `MainActivity` is a lightweight game launcher and profile selector.

## Profiles

`Eco` disables this optional game-start reclaim. `Balance` uses conservative
memory-pressure thresholds. `Rise` allows reclaim to start below 35% available
RAM, still capped by the online CPU count. These profiles do not write CPU/GPU
frequency nodes; Qualcomm thermal and power policy remains in control.

The app has no overlay service, screen-lock mode, crosshair, screenshot hook,
network QoS, DND automation, or FPS counter. Those need separate platform
integration and device validation. No broad sysfs/cpuset SELinux grants or init
service are needed for this implementation.
