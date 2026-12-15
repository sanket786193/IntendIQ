# Monochrome Data Visualization & Chart Guidelines

Telemetry charts are implemented in `DashboardOverviewPage.tsx` and `AnalyticsPage.tsx` using Recharts wrapped inside `ChartContainer.tsx`, consuming `frontend/src/shared/utils/chartTheme.ts`.

## Monochrome Palette (`getMonochromeChartTheme`)

| Role | Dark Mode (`#09090B`) | Light Mode (`#FFFFFF`) |
|---|---|---|
| Primary series (`seriesPrimary`) | `#FAFAFA` | `#09090B` |
| Secondary series (`seriesSecondary`) | `#A1A1AA` | `#71717A` |
| Tertiary series (`seriesTertiary`) | `#52525B` | `#A1A1AA` |
| Error anomaly series (`seriesCritical`) | `#EF4444` + `strokeDasharray="4 3"` | `#EF4444` + `strokeDasharray="4 3"` |
| Gridlines (`grid`) | `#27272A` (`vertical={false}`) | `#E4E4E7` (`vertical={false}`) |
| Axis ticks (`axis`) | `#A1A1AA` (`fontSize: 11`) | `#71717A` (`fontSize: 11`) |

## Functional Standards

1. **Consistent Heights**: All chart containers maintain `h-56` (`224px`) inside `ChartContainer` for visual alignment across dashboard columns.
2. **Accessible Data Table Fallback**: Every `ChartContainer` provides a `Data table` / `View chart` toggle (`aria-expanded`) exposing raw tabular bucket numbers alongside units and explicit empty/error states.
3. **Pattern + Contrast Pairing**: Secondary area lines combine `strokeDasharray="4 3"` with fill opacity restraint (`0.12`–`0.18`) so overlapping log volume and error series stay legible for color-vision-deficient users and monochrome prints.
