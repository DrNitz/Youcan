# DESIGN.md — Youcan Design System

Youcan is a calm, tactile study timer, schedule organizer, and distraction blocker built with Jetpack Compose and Material 3. Its default visual identity is **Ember Ink**: warm paper and graphite surfaces anchored by a single amber accent.

---

## 1. Color System (**Ember Ink** Default)

Never use default blue-purple gradients, neon glow washes, or unmotivated rainbow palettes. Keep color restrained so focus timers and active schedule blocks hold attention cleanly.

| Token | Light Mode (Warm Paper) | Dark Mode (Warm Graphite) | Purpose |
|---|---|---|---|
| `background` | `#F7F3EA` (`EmberLightBg`) | `#121110` (`EmberDarkBg`) | Screen canvas behind cards |
| `surface` | `#FFFDF9` (`EmberLightSurface`) | `#171613` (`EmberDarkSurface`) | Primary card & sheet surface |
| `surfaceContainer`..`Highest` | `#ECE6D8` .. `#DBD2C0` | `#201E1A` .. `#322E27` | Elevated containers, pills, navigation dock |
| `primary` (Accent) | `#8A5A16` (`EmberLightPrimary`) | `#E5A45C` (`EmberDarkPrimary`) | Primary CTAs, active nav tab, timer focus ring |
| `primaryContainer` | `#F6E2C0` | `#3D2B12` | Completed states, active toggles, pill selection |
| `onSurface` / `onSurfaceVariant` | `#1B1813` / `#5A5448` | `#F3EEE4` / `#ADA598` | Editorial ink & muted captions |
| `outline` / `outlineVariant` | `#B9B0A0` / `#D8CFBE` | `#3A352D` / `#2A2620` | Hairline dividers & L-card dashed timeline rails |

Users can switch between curated palettes (`PomodoroTheme` in `AppPreferences.kt`) and optional AMOLED true black (`#000000`). Status colors remain semantic (sage/emerald for safe focus progress, amber for warnings, crimson `#EF4444` only for urgent `<48h` deadlines or destructive actions).

---

## 2. Surface Physics (`ThemeStyle`)

All primary cards, segmented pills, and primary tactile buttons render through `Modifier.tactileSurface` (`core/designsystem/TactileModifiers.kt`):

- **Claymorphism (`ThemeStyle.CLAYMORPHISM`, default)**: Soft corner geometry (`18dp`–`28dp`), subtle top-left highlight bevel and drop depth gradient rendered strictly behind foreground content so text contrast stays crisp.
- **Neumorphism (`ThemeStyle.NEUMORPHISM`)**: Same-plane extruded surfaces with light/shadow directional bevels.
- **Monochrome (`ThemeStyle.MONOCHROME`)**: Paper/obsidian matte surfaces with `1dp` hairline borders honoring the active palette accent.

---

## 3. Typography & Numeric Clarity

Defined in `core/designsystem/Type.kt` (`YoucanTypography`):

- **Display**: `48sp` / `36sp` / `28sp` SemiBold–Medium for clock faces and hero metrics.
- **Headings**: `22sp` Bold (`headlineLarge`), `17sp` SemiBold (`titleLarge`), `15sp` Medium (`titleMedium`).
- **Body**: `15sp` (`bodyLarge`), `13sp` (`bodyMedium`), `12sp` (`bodySmall`).
- **Tabular Numerals**: Always apply `fontFeatureSettings = "tnum"` on timers, clocks, schedule time rails, percentages, countdown digits, and analytics counters so changing numbers never jitter horizontally.

---

## 4. Radii & Rhythm Scale

Defined in `core/designsystem/Shape.kt`:

- **Tokens**: `4dp` (micro tags), `8dp` (`small` chips/fields), `12dp` (`medium` inputs/buttons), `14dp` (`CompactCardShape`), `18dp` (`StandardCardShape`), `20dp` (`large` schedule timeline cards), `24dp` (`HeroCardShape`), `28dp` (`DialogShape`), `CircleShape` (`PillShape` for primary pills & status badges).
- Vary section density deliberately: hero focus / active schedule blocks breathe (`20dp` padding, `24dp` radius); supporting lists remain compact (`12dp`–`14dp` padding).

---

## 5. Adaptive Layout & Touch Targets

Defined in `core/designsystem/AdaptiveInsets.kt`:

- **Width Classes**:
  - `COMPACT` (`< 600dp`): single-column phone layout, bottom `YoucanFloatingNavBar`.
  - `MEDIUM` (`600dp–839dp`): foldable / small tablet layout, adaptive rail & grid columns.
  - `EXPANDED` (`>= 840dp`): tablet / desktop layout with `ExpandableSideBar` and multi-column content grids.
- **Minimum Touch Targets**: All interactive buttons, chips, checkboxes, and tab segments must maintain at least `40dp`–`48dp` touch height (`MinTouchTargetBox` where visual icons are compact).
- **Bottom Overlay Clearance**: Scrollable screens must apply `rememberBottomOverlayClearance(hasFab = ...)` so the floating navigation dock and FAB never obscure list footers or buttons.

---

## 6. Motion & Copy Discipline

- **Purposeful Motion Only**: Use spring transitions (`Spring.StiffnessMediumLow`) for interactive presses, progress arcs, and state changes. Do not attach `rememberInfiniteTransition` to static brand logos or idle cards; only run continuous pulse animations while a live focus timer is actively ticking or a `<48h` urgent alert needs attention.
- **Editorial Copy Rules**: Keep labels short, concrete, and literal. Avoid generic AI filler (`"World-Class"`, `"Unlock your potential"`, template names) and do not use em dashes (`—`) in user-facing copy.
