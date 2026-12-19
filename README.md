# PICXY Dialer

Part of the **PICXY Suite** (`Communication`) — a 100% native minimalist Android app crafted with **Kotlin** & **Jetpack Compose**.

## Features
- **Liquid Glass UI** powered by [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) + new PICXY color palette (`#080808` → `#F4F4F0`)
- Bundled **Inter** typography + 100% official **Tabler Icons**
- **Glass dialpad** with tappable number pad, contacts search & one-tap `ACTION_CALL`
- **Instant contact search** by name or number
- **Recents**: native `CallLog` feed with type, duration & relative time
- **Contacts**: full `ContactsContract` list with letter headers and instant call
- Guided **runtime permissions** for contacts, call log & phone
- Built, tested, linted, and signed 100% on GitHub Actions
- **Formatted dialpad, favorites & default-dialer role** — smart number grouping, starred contacts, RoleManager shortcut

---

## 🎨 Color Palette

| Role | Hex |
| :--- | :--- |
| Main Background | `#080808` |
| Secondary Background | `#151515` |
| Cards & Panels | `#1B1B1B` |
| Inner Surface | `#202020` |
| Primary White | `#F4F4F0` |
| Secondary White | `#EDEDE8` |
| Soft White | `#E3E3DC` |

## 🏗 Architecture
Compose dialpad + recents + contacts over CallLog/ContactsContract providers; formatting, search and duration logic live in `DialerLogic` (unit-tested).

## 🔐 Permissions
- `android.permission.READ_CONTACTS`
- `android.permission.READ_CALL_LOG`
- `android.permission.CALL_PHONE`

All permissions are requested at runtime with an explanation; nothing is uploaded — every operation is local to the device.

## ✅ Testing
- `./gradlew testDebugUnitTest` — number formatting, contact search, call duration — pure JVM, no device needed.
- CI on every push: debug + release assemble, `bundleRelease`, non-blocking osv-scanner dependency report, and SHA-256 checksums published with the GitHub release.

## Liquid Glass UI

Tactile keypad identity: keypad keys stay solid for legibility; navigation, dialogs and chips are liquid glass.

- Shared design system in `ui/theme/` (`PicxyColors`, `PicxyTypography`, `PicxyShapes`, `PicxyDimensions`, `PicxyMotion`) and `ui/glass/PicxyGlass.kt` (`GlassSurface`, `GlassButton` variants, `GlassIconButton`, `GlassToggle`, `GlassChip`, `GlassProgress`, `GlassToolbar`, `GlassTabBar`, `GlassDialog`, `glassSheet`, `GlassScrim`).
- Real backdrop rendering via [Kyant0/AndroidLiquidGlass `backdrop` 1.0.0](https://github.com/Kyant0/AndroidLiquidGlass): one `rememberLayerBackdrop` host per activity, `drawBackdrop { vibrancy + blur + lens }` in every glass component — no fake translucency, no generic blur rectangles.
- Every control keeps a **functional opaque fallback** when no backdrop is present; 48dp touch targets, TalkBack roles, reduced-motion springs.
- Monochrome 9-hex palette, Inter typeface, Tabler Outline icons only (see `STANDARDS.md` in the suite).

## License

Licensed under the [GNU General Public License v3.0](LICENSE) — see [LICENSE](LICENSE) for the full text.
