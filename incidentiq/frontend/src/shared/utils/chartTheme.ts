export interface MonochromeChartTheme {
  seriesPrimary: string;
  seriesSecondary: string;
  seriesTertiary: string;
  seriesCritical: string;
  seriesSuccess: string;
  grid: string;
  axis: string;
  tooltipStyle: {
    backgroundColor: string;
    borderColor: string;
    borderRadius: string;
    color: string;
    fontSize: number;
  };
}

export function getMonochromeChartTheme(scheme: 'light' | 'dark'): MonochromeChartTheme {
  const isLight = scheme === 'light';
  return {
    seriesPrimary: isLight ? '#09090B' : '#FAFAFA',
    seriesSecondary: isLight ? '#71717A' : '#A1A1AA',
    seriesTertiary: isLight ? '#A1A1AA' : '#52525B',
    seriesCritical: '#EF4444',
    seriesSuccess: isLight ? '#15803D' : '#22C55E',
    grid: isLight ? '#E4E4E7' : '#27272A',
    axis: isLight ? '#71717A' : '#A1A1AA',
    tooltipStyle: {
      backgroundColor: isLight ? '#FFFFFF' : '#141414',
      borderColor: isLight ? '#E4E4E7' : '#27272A',
      borderRadius: '6px',
      color: isLight ? '#09090B' : '#FAFAFA',
      fontSize: 12,
    },
  };
}
