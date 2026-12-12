import type {
  ActiveModulePreferenceKey,
  NavigationItem,
  PlatformNavigationResponse,
} from '@/shared/api/types';
import { DEFAULT_NON_ADVISORY_NOTICE } from '@/shared/components/NonAdvisoryNotice';

export const DEFAULT_NAVIGATION_ITEMS: NavigationItem[] = [
  {
    moduleKey: 'PORTFOLIO',
    labelPtBr: 'Portfólio',
    routePath: '/portfolio',
    displayOrder: 1,
    defaultLanding: true,
    availabilityStatus: 'AVAILABLE',
    futureNoticePtBr: null,
    children: [],
  },
  {
    moduleKey: 'RADAR',
    labelPtBr: 'Radar',
    routePath: '/radar',
    displayOrder: 2,
    defaultLanding: false,
    availabilityStatus: 'AVAILABLE',
    futureNoticePtBr: null,
    children: [],
  },
  {
    moduleKey: 'MONITOR',
    labelPtBr: 'Monitor',
    routePath: '/monitor',
    displayOrder: 3,
    defaultLanding: false,
    availabilityStatus: 'AVAILABLE',
    futureNoticePtBr: null,
    children: [
      {
        moduleKey: 'MONITOR_ALERTS',
        labelPtBr: 'Alertas',
        routePath: '/monitor',
        displayOrder: 1,
        defaultLanding: false,
        availabilityStatus: 'AVAILABLE',
        futureNoticePtBr: null,
        children: [],
      },
      {
        moduleKey: 'NEWS',
        labelPtBr: 'Notícias',
        routePath: '/monitor/news',
        displayOrder: 2,
        defaultLanding: false,
        availabilityStatus: 'AVAILABLE',
        futureNoticePtBr: null,
        children: [],
      },
      {
        moduleKey: 'MONEY_FLOW',
        labelPtBr: 'Money Flow',
        routePath: '/monitor/money-flow',
        displayOrder: 3,
        defaultLanding: false,
        availabilityStatus: 'FUTURE_EXTENSION',
        futureNoticePtBr:
          'O módulo Money Flow está planejado como extensão futura da plataforma para leitura de fluxo institucional e liquidez, mantendo postura estritamente informativa.',
        children: [],
      },
      {
        moduleKey: 'TOPO_HUNTER',
        labelPtBr: 'Topo Hunter',
        routePath: '/monitor/topo-hunter',
        displayOrder: 4,
        defaultLanding: false,
        availabilityStatus: 'FUTURE_EXTENSION',
        futureNoticePtBr:
          'O módulo Topo Hunter está planejado como extensão futura da plataforma para monitoramento de exaustão de tendência e regiões extremas, sem recomendação de compra ou venda.',
        children: [],
      },
    ],
  },
  {
    moduleKey: 'STOCKS',
    labelPtBr: 'Stocks',
    routePath: '/stocks',
    displayOrder: 4,
    defaultLanding: false,
    availabilityStatus: 'AVAILABLE',
    futureNoticePtBr: null,
    children: [],
  },
  {
    moduleKey: 'BUBBLE',
    labelPtBr: 'Bubble',
    routePath: '/bubble',
    displayOrder: 5,
    defaultLanding: false,
    availabilityStatus: 'AVAILABLE',
    futureNoticePtBr: null,
    children: [],
  },
  {
    moduleKey: 'TECHNICAL_ANALYSIS',
    labelPtBr: 'Análise Técnica',
    routePath: '/technical-analysis',
    displayOrder: 6,
    defaultLanding: false,
    availabilityStatus: 'AVAILABLE',
    futureNoticePtBr: null,
    children: [],
  },
  {
    moduleKey: 'SOCIAL',
    labelPtBr: 'Social',
    routePath: '/social',
    displayOrder: 7,
    defaultLanding: false,
    availabilityStatus: 'AVAILABLE',
    futureNoticePtBr: null,
    children: [],
  },
  {
    moduleKey: 'DEEP_CHART',
    labelPtBr: 'Deep Chart',
    routePath: '/deep-chart',
    displayOrder: 8,
    defaultLanding: false,
    availabilityStatus: 'AVAILABLE',
    futureNoticePtBr: null,
    children: [],
  },
];

export const DEFAULT_PLATFORM_NAVIGATION: PlatformNavigationResponse = {
  defaultLandingRoute: '/portfolio',
  unrestrictedOpenAccess: true,
  items: DEFAULT_NAVIGATION_ITEMS,
  universalNonAdvisoryNotice: DEFAULT_NON_ADVISORY_NOTICE,
};

export function resolveActiveModuleFromPath(pathname: string): ActiveModulePreferenceKey {
  if (pathname.startsWith('/radar')) return 'RADAR';
  if (pathname.startsWith('/monitor/news') || pathname.startsWith('/news')) return 'NEWS';
  if (pathname.startsWith('/monitor/money-flow')) return 'MONEY_FLOW';
  if (pathname.startsWith('/monitor/topo-hunter')) return 'TOPO_HUNTER';
  if (pathname.startsWith('/monitor')) return 'MONITOR_ALERTS';
  if (pathname.startsWith('/stocks')) return 'STOCKS';
  if (pathname.startsWith('/bubble')) return 'BUBBLE';
  if (pathname.startsWith('/technical-analysis')) return 'TECHNICAL_ANALYSIS';
  if (pathname.startsWith('/social')) return 'SOCIAL';
  if (pathname.startsWith('/deep-chart')) return 'DEEP_CHART';
  return 'PORTFOLIO';
}
