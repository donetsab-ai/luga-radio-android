# LogCat troubleshooting notes

This document tracks **known non-critical LogCat messages** seen on some devices/ROMs and how to interpret them.

## 1) WindowManager: destroySurfaces...

Example:
```
E WindowManager: win=Window{... u0 lradio.app/lradio.app.MainActivity} destroySurfaces: appStopped=true ...
```

### What it usually means
On some Android builds (and especially with OEM ROMs / desktop mode / multi-window), `WindowManager` may log this
as an **error** while the Activity surface is being destroyed during a normal stop/visibility transition
(e.g. app launch splash → activity, activity stop → background, rotation, etc.).

### Is it dangerous?
If there is **no crash / ANR / black screen**, it is typically **harmless noise** from the system service.

### When to worry
Only investigate further if it correlates with:
- a visible UI glitch (blank screen / flicker),
- an Activity that immediately closes,
- or a crash/ANR around the same timestamp.

In that case, search the LogCat *around the same time* for:
- `FATAL EXCEPTION`,
- `AndroidRuntime`,
- `ActivityManager: ANR`,
- or Compose/Media3 stack traces.

---

## 2) ashmem: Pinning is deprecated since Android Q

Example:
```
E ashmem: Pinning is deprecated since Android Q. Please use trim or other methods.
```

### What it means
This is a **platform/runtime warning** about legacy ashmem pinning APIs. It is commonly printed by
vendor GPU drivers, emulators, or older native components and does not necessarily originate from the app code.

### Can we fix it in app code?
Usually **no**, unless the app itself (or a native dependency) explicitly calls old ashmem pinning APIs.
In this project there is no direct ashmem usage. If the message is frequent and problematic, it typically requires
updating the vendor component, emulator image, or the native library version.

---

## Quick checklist
- ✅ App starts, UI renders, audio works, no crash → logs can be ignored.
- ❗ If there is a crash → share the `FATAL EXCEPTION` block and ~200 lines before it.
- ❗ If there is a blank screen/freeze → share logs around the first UI frame and any `ANR` messages.
