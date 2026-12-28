import {
  Chart as ChartJS,
  CategoryScale,
  LinearScale,
  BarElement,
  LineElement,
  PointElement,
  ArcElement,
  Tooltip,
  Legend,
  Filler,
} from 'chart.js';

ChartJS.register(
  CategoryScale,
  LinearScale,
  BarElement,
  LineElement,
  PointElement,
  ArcElement,
  Tooltip,
  Legend,
  Filler
);

export const EDITORIAL_CHART_COLORS = {
  ink: '#1E1B18',
  accent: '#B84A1A',
  accentSoft: 'rgba(184, 74, 26, 0.16)',
  beige: '#C9BCAE',
  success: '#1F6A45',
  warning: '#8E5B0E',
  danger: '#9E2A2B',
  info: '#2B4C7E',
  muted: '#5F574F',
  grid: '#E6DDD0',
};
