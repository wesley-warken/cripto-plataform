import { Suspense, lazy } from 'react';
import { BrowserRouter, Navigate, Route, Routes, useLocation, useParams } from 'react-router';
import { AppShell } from '@/app/layout/AppShell';
import { FutureExtensionBannerPage } from '@/app/pages/FutureExtensionBannerPage';
import PortfolioPage from '@/features/portfolio/PortfolioPage';

const RadarPage = lazy(() => import('@/features/radar/RadarPage'));
const MonitorAlertsPage = lazy(() => import('@/features/monitor/MonitorAlertsPage'));
const StocksPage = lazy(() => import('@/features/stocks/StocksPage'));
const StockDetailPage = lazy(() =>
  import('@/features/stocks/StocksPage').then((mod) => ({ default: mod.StockDetailPage })),
);
const BubblePage = lazy(() => import('@/features/bubble/BubblePage'));
const TechnicalAnalysisPage = lazy(
  () => import('@/features/technical-analysis/TechnicalAnalysisPage'),
);
const SocialRankingPage = lazy(() => import('@/features/social/SocialRankingPage'));
const NewsFeedPage = lazy(() => import('@/features/news/NewsFeedPage'));
const DeepChartPage = lazy(() => import('@/features/deep-chart/DeepChartPage'));

function RouteSkeletonFallback() {
  return (
    <div className="t-skel space-y-4 py-2" aria-busy="true" aria-label="Carregando módulo">
      <div className="t-skel-skeleton h-8 w-48 rounded-[var(--radius-control)] bg-elevated" />
      <div className="t-skel-skeleton h-28 w-full rounded-[var(--radius-panel)] bg-elevated" />
      <div className="t-skel-skeleton h-64 w-full rounded-[var(--radius-panel)] bg-elevated" />
    </div>
  );
}

function LegacyStockDetailRedirect() {
  const { ticker } = useParams<{ ticker: string }>();
  const location = useLocation();
  const cleanTicker = encodeURIComponent((ticker ?? '').toUpperCase());
  return <Navigate to={`/stocks/ticker/${cleanTicker}${location.search}`} replace />;
}

function LegacyNewsRedirect() {
  const location = useLocation();
  return <Navigate to={`/monitor/news${location.search}`} replace />;
}

export function AppRoutes() {
  return (
    <Routes>
      <Route element={<AppShell />}>
        <Route index element={<Navigate to="/portfolio" replace />} />
        <Route
          path="/portfolio"
          element={
            <Suspense fallback={<RouteSkeletonFallback />}>
              <PortfolioPage />
            </Suspense>
          }
        />
        <Route
          path="/radar"
          element={
            <Suspense fallback={<RouteSkeletonFallback />}>
              <RadarPage />
            </Suspense>
          }
        />
        <Route
          path="/monitor"
          element={
            <Suspense fallback={<RouteSkeletonFallback />}>
              <MonitorAlertsPage />
            </Suspense>
          }
        />
        <Route
          path="/monitor/news"
          element={
            <Suspense fallback={<RouteSkeletonFallback />}>
              <NewsFeedPage />
            </Suspense>
          }
        />
        <Route
          path="/monitor/money-flow"
          element={
            <FutureExtensionBannerPage
              title="Money Flow"
              description="O módulo Money Flow está planejado como extensão futura da plataforma para acompanhar fluxo institucional, rotação de liquidez e concentração de capital entre mercados."
              plannedScope="Enquanto esta extensão não é habilitada, utilize o Portfólio, o Radar, o Bubble e a central de Notícias com acesso aberto irrestrito."
            />
          }
        />
        <Route
          path="/monitor/topo-hunter"
          element={
            <FutureExtensionBannerPage
              title="Topo Hunter"
              description="O módulo Topo Hunter está planejado como extensão futura da plataforma para monitoramento informativo de exaustão de tendência e extremos de ciclo."
              plannedScope="Nenhuma funcionalidade atual é bloqueada; todos os demais módulos permanecem plenamente acessíveis sob postura estritamente informativa."
            />
          }
        />
        <Route
          path="/stocks"
          element={
            <Suspense fallback={<RouteSkeletonFallback />}>
              <StocksPage />
            </Suspense>
          }
        />
        <Route
          path="/stocks/ticker/:symbol"
          element={
            <Suspense fallback={<RouteSkeletonFallback />}>
              <StockDetailPage />
            </Suspense>
          }
        />
        <Route path="/stocks/:ticker" element={<LegacyStockDetailRedirect />} />
        <Route
          path="/bubble"
          element={
            <Suspense fallback={<RouteSkeletonFallback />}>
              <BubblePage />
            </Suspense>
          }
        />
        <Route
          path="/technical-analysis"
          element={
            <Suspense fallback={<RouteSkeletonFallback />}>
              <TechnicalAnalysisPage />
            </Suspense>
          }
        />
        <Route
          path="/social"
          element={
            <Suspense fallback={<RouteSkeletonFallback />}>
              <SocialRankingPage />
            </Suspense>
          }
        />
        <Route path="/news" element={<LegacyNewsRedirect />} />
        <Route
          path="/deep-chart"
          element={
            <Suspense fallback={<RouteSkeletonFallback />}>
              <DeepChartPage />
            </Suspense>
          }
        />
        <Route path="*" element={<Navigate to="/portfolio" replace />} />
      </Route>
    </Routes>
  );
}

export function AppRouter() {
  return (
    <BrowserRouter>
      <AppRoutes />
    </BrowserRouter>
  );
}
