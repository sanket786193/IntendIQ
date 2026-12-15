# IncidentIQ Design Principles

IncidentIQ follows an engineering-first monochrome design philosophy modeled after high-signal developer tools such as Vercel, Linear, Raycast, GitHub, and shadcn/ui.

## Core Principles

1. **Zero Decorative Noise**: Surfaces, borders, typography, and primary interactive controls remain strictly black, white, and neutral gray (`#09090B` dark canvas, `#141414` elevated card surface, `#FAFAFA` foreground). Blue, purple, neon, gradient fills, and glassmorphism are intentionally avoided.
2. **Restrained Operational Semantics**: Color appears exclusively where an engineer must triage operational state immediately — severity levels (`CRITICAL` `#EF4444`, `HIGH` `#F97316`, `MEDIUM` `#EAB308`), failure states, and recovery/resolved verification (`#22C55E`).
3. **Facts Before Speculation**: Incident pages separate verified observed logs and timeline audits from AI-generated root cause hypotheses, requiring interactive evidence citation inspection (`EvidenceDrawer`).
4. **High Information Density Without Clutter**: Tabular numerals (`tabular-nums`), monospaced identifiers (`font-mono`), single-line border separators (`1px`), and compact toolbars prioritize rapid scanning over oversized KPI banners.
5. **Keyboard-First Triage**: Global `Cmd/Ctrl + K` Command Palette navigation, semantic `<dialog>` focus management, keyboard-sorted tables, and accessible skip links let responders navigate without mouse hunting.
6. **Motion Restraint**: Surface and state transitions stay within `150ms ease-out` and collapse completely when `prefers-reduced-motion: reduce` is enabled.
