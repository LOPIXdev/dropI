# Design language

DropI feels like an editorial notebook that grows: calm paper, one confident green, and a single expressive moment when a thought is dropped. Editorial productivity, organic minimalism, expressive interaction.

## Identity

The mark is the supplied teardrop logo. `brand/build_brand_assets.py` regenerates every derived file from `brand/source/dropi-logo-original.jpeg` without redrawing or tracing it: transparent mark, wordmark and lockups (forest and ivory), the web icons, the maskable icon, and the Android and Wear launcher and in-app mark resources. Variants are written to `brand/variants/`. Web copies live in `web/public/`.

| Role | Value |
| --- | --- |
| Forest (ink, primary action) | `#193824` |
| Fern (secondary, links, focus) | `#326344` |
| Moss (accents, ripples) | `#87a478` |
| Mist (wash, soft fills) | `#dde7d2` |
| Ivory (paper) | `#f5f3eb` |
| Sheet (writing surface) | `#fffefa` |

Use the semantic values at the top of `web/src/style.css` when translating the design to another client. Keep a visible text label alongside every sync state. Colour never carries state alone.

## Type

A system serif (Iowan Old Style, Palatino, Georgia) carries brand moments: the prompt, headings, day separators and drop text. A system sans-serif (Segoe UI Variable, system-ui) carries controls and metadata. No fonts are downloaded.

## Shape and space

Spacing steps are 4/8/16/24/32 px. Controls are at least 44 px tall on touch pointers. The signature **Drop it** button has one sharp corner and three round ones, echoing the teardrop. Keyboard focus uses a ring outside the control.

## Layout

The web app is one surface: a composer on ruled paper above a thread of your drops. From 1000 px a rail with the lockup, date and connection state sits beside the stream. Below that the rail collapses into a header. Safe-area insets apply on notched devices. The layout is checked at 1440, 1280, 768, 390 and 320 px.

## Drop motion

On a successful local save the droplet leaves **Drop it**, falls to the surface of **Your drops**, ripples once, and the new entry makes room and settles in. The row carries its animation clock across the **Pending** to **Synced** remount so it never replays. Rules: save first, animate second; never block typing; never show a synced state that the server has not confirmed; under `prefers-reduced-motion` use a short fade only. The implementation is `web/src/motion.ts`.

## Archive

Days are separated by serif headings and sessions (drops within ten minutes of each other) share a thread. Rows show the time, the source, a state label and the full text. Long text is clamped with **Show full text** and never truncated in data. Secondary actions (Delete) live in **More actions**. Destructive steps need a second confirmation.

## Native clients

Android and Wear OS use the same palette, mark, serif headings and **Drop it** wording through Compose themes. The phone uses a teardrop-corner primary button. The watch uses a dark forest scheme sized for the round screen. Native reliability code (outboxes, WorkManager, speech) is unchanged by the redesign.
