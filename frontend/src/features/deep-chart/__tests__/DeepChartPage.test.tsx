import { QueryClient } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CurrencyProvider } from '@/app/providers/CurrencyContext';
import { QueryProvider } from '@/app/providers/QueryProvider';
import { ThemeProvider } from '@/app/providers/ThemeProvider';
import type { DeepChartAnalysisResponse, DeepChartHistoryPageResponse } from '@/shared/api/types';
import { DeepChartPage } from '../DeepChartPage';

vi.mock('@/shared/components/reactbits/DotGrid', () => ({
  default: () => <div data-testid="mock-dotgrid" />,
}));

function jsonResponse(body: unknown, status = 200, headers: Record<string, string> = {}): Response {
  return new Response(status === 204 ? null : JSON.stringify(body), {
    status,
    headers: {
      'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json',
      ...headers,
    },
  });
}

const COMPLETED_ANALYSIS: DeepChartAnalysisResponse = {
  id: '6e4a92d1-2f43-4d9c-9a51-0f9e530e7712',
  status: 'COMPLETED',
  previewImageUrl: '/api/v1/deep-chart/analyses/6e4a92d1-2f43-4d9c-9a51-0f9e530e7712/image',
  sanitizedMimeType: 'image/png',
  sanitizedSizeBytes: 245000,
  imageWidth: 1280,
  imageHeight: 720,
  marketHint: 'CRYPTO',
  detectedSymbol: 'BTC/USD',
  detectedTimeframe: '1D',
  priceScaleDetected: true,
  predominantTrend: 'BULLISH',
  observedPatterns: [
    {
      name: 'Triângulo Ascendente',
      description: 'Fundos ascendentes pressionando resistência horizontal.',
      confidenceLabel: 'ALTA',
    },
  ],
  supportRegions: [
    { priceLow: '64200.00', priceHigh: '64850.50', note: 'Base da linha de tendência ascendente' },
  ],
  resistanceRegions: [
    { priceLow: '69500.00', priceHigh: '70100.00', note: 'Topo horizontal testado três vezes' },
  ],
  technicalSummary:
    'A estrutura de velas diárias mantém sequência de fundos ascendentes com compressão sob a faixa de resistência horizontal.',
  partialScaleNotice: null,
  retryable: false,
  nonAdvisoryDisclaimer:
    'Leitura estritamente informativa e educacional. Não constitui recomendação de compra, venda ou alocação.',
  aiProviderUsed: 'GEMINI_FREE',
  aiModelUsed: 'gemini-2.5-flash',
  processingDurationMs: 1420,
  createdAt: '2026-12-12T15:00:00Z',
};

const PARTIAL_ANALYSIS: DeepChartAnalysisResponse = {
  ...COMPLETED_ANALYSIS,
  id: '11111111-2222-3333-4444-555555555555',
  status: 'COMPLETED_PARTIAL_NO_SCALE',
  detectedSymbol: 'ETH',
  priceScaleDetected: false,
  supportRegions: [],
  resistanceRegions: [],
  partialScaleNotice:
    'Escala numérica de preços ausente na imagem; valores exatos de suporte e resistência não puderam ser extraídos.',
};

function createHistoryResponse(items: DeepChartAnalysisResponse[]): DeepChartHistoryPageResponse {
  return {
    items,
    page: 0,
    size: 25,
    totalElements: items.length,
    totalPages: items.length > 0 ? 1 : 0,
    acceptedFormats: ['image/png', 'image/jpeg', 'image/webp'],
    maxFileSizeBytes: 10485760,
  };
}

function renderDeepChart() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryProvider client={client}>
      <ThemeProvider>
        <CurrencyProvider disableRemoteSync>
          <DeepChartPage />
        </CurrencyProvider>
      </ThemeProvider>
    </QueryProvider>,
  );
}

describe('DeepChartPage (US4 — T063)', () => {
  beforeEach(() => {
    vi.stubGlobal('URL', {
      ...URL,
      createObjectURL: vi.fn(() => 'blob:https://localhost/chart-preview-1'),
      revokeObjectURL: vi.fn(),
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('pre-validates SVG and > 10 MB files client-side before sending any POST request', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = String(input);
      if (url.includes('/api/v1/deep-chart/analyses')) {
        return jsonResponse(createHistoryResponse([]));
      }
      return jsonResponse({}, 404);
    });

    renderDeepChart();
    const input = screen.getByLabelText(/Selecionar imagem de gráfico/i);

    const svgFile = new File(['<svg><script>alert(1)</script></svg>'], 'chart.svg', {
      type: 'image/svg+xml',
    });
    fireEvent.change(input, { target: { files: [svgFile] } });

    expect(await screen.findByText(/Formato SVG bloqueado por segurança/i)).toBeInTheDocument();

    const oversizedFile = new File([new Uint8Array(10)], 'huge.png', { type: 'image/png' });
    Object.defineProperty(oversizedFile, 'size', { value: 11 * 1024 * 1024 });
    fireEvent.change(input, { target: { files: [oversizedFile] } });

    expect(await screen.findByText(/Arquivo acima do limite permitido/i)).toBeInTheDocument();

    const postCalls = fetchMock.mock.calls.filter((call) => call[1]?.method === 'POST');
    expect(postCalls).toHaveLength(0);
  });

  it('renders DotGrid backdrop strictly in empty state and disables it under prefers-reduced-motion', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(jsonResponse(createHistoryResponse([])));

    // Motion allowed -> DotGrid backdrop present
    renderDeepChart();
    expect(screen.getByTestId('deep-chart-dotgrid-backdrop')).toBeInTheDocument();

    // Reduced motion enabled -> DotGrid backdrop omitted
    const originalMatchMedia = window.matchMedia;
    Object.defineProperty(window, 'matchMedia', {
      writable: true,
      value: (query: string) => ({
        matches: query.includes('prefers-reduced-motion'),
        media: query,
        onchange: null,
        addListener: () => {},
        removeListener: () => {},
        addEventListener: () => {},
        removeEventListener: () => {},
        dispatchEvent: () => false,
      }),
    });

    const { container } = renderDeepChart();
    expect(
      container.querySelector('[data-testid="deep-chart-dotgrid-backdrop"]'),
    ).not.toBeInTheDocument();

    Object.defineProperty(window, 'matchMedia', { writable: true, value: originalMatchMedia });
  });

  it('shows preview, thinking-states during upload, then complete structured reading with inseparable NonAdvisoryNotice', async () => {
    const user = userEvent.setup();
    let resolvePost!: (res: Response) => void;
    const postPromise = new Promise<Response>((resolve) => {
      resolvePost = resolve;
    });

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = String(input);
      if (url.includes('/api/v1/deep-chart/analyses') && init?.method === 'POST') {
        return postPromise;
      }
      return jsonResponse(createHistoryResponse([]));
    });

    renderDeepChart();
    const input = screen.getByLabelText(/Selecionar imagem de gráfico/i);
    const pngFile = new File([new Uint8Array([137, 80, 78, 71])], 'btc-1d.png', {
      type: 'image/png',
    });
    fireEvent.change(input, { target: { files: [pngFile] } });

    expect(screen.getByAltText(/Pré-visualização do gráfico/i)).toHaveAttribute(
      'src',
      'blob:https://localhost/chart-preview-1',
    );
    // DotGrid must NOT remain once preview is shown
    expect(screen.queryByTestId('deep-chart-dotgrid-backdrop')).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Gerar leitura' }));
    expect(
      await screen.findByText(/Validando captura, removendo metadados/i),
    ).toBeInTheDocument();

    resolvePost(jsonResponse(COMPLETED_ANALYSIS, 201));

    expect(await screen.findByText('Leitura técnica estruturada')).toBeInTheDocument();
    expect(screen.getByText('Leitura IA')).toBeInTheDocument();
    expect(screen.getByText('Triângulo Ascendente')).toBeInTheDocument();
    expect(screen.getByText(/64\.200,00 – 64\.850,50/)).toBeInTheDocument();
    expect(screen.getByText(/69\.500,00 – 70\.100,00/)).toBeInTheDocument();
    expect(
      screen.getByText(/Não constitui recomendação de compra, venda ou alocação/i),
    ).toBeInTheDocument();
  });

  it('displays PartialScaleNotice when backend returns COMPLETED_PARTIAL_NO_SCALE', async () => {
    const user = userEvent.setup();
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (_input, init) => {
      if (init?.method === 'POST') {
        return jsonResponse(PARTIAL_ANALYSIS, 201);
      }
      return jsonResponse(createHistoryResponse([]));
    });

    renderDeepChart();
    const input = screen.getByLabelText(/Selecionar imagem de gráfico/i);
    fireEvent.change(input, {
      target: { files: [new File([new Uint8Array([137, 80, 78, 71])], 'eth.png', { type: 'image/png' })] },
    });

    await user.click(screen.getByRole('button', { name: 'Gerar leitura' }));

    expect(await screen.findByText(/Leitura parcial — escala de preços ausente/i)).toBeInTheDocument();
    expect(
      screen.getByText(/valores exatos de suporte e resistência não puderam ser extraídos/i),
    ).toBeInTheDocument();
  });

  it('preserves image preview on 503 AI_QUOTA_EXCEEDED and completes reading via /retry', async () => {
    const user = userEvent.setup();
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = String(input);
      if (url.endsWith('/retry') && init?.method === 'POST') {
        return jsonResponse(COMPLETED_ANALYSIS, 200);
      }
      if (url.includes('/api/v1/deep-chart/analyses') && init?.method === 'POST') {
        return jsonResponse(
          {
            type: 'https://cryptostocks.local/errors/ai-quota-exceeded',
            title: 'Limite Temporário da IA Gratuita Atingido',
            status: 503,
            detail:
              'A cota gratuita de análise de imagens foi temporariamente atingida. Sua imagem permanece salva na pré-visualização.',
            code: 'AI_QUOTA_EXCEEDED',
            timestamp: '2026-12-12T15:00:00Z',
            traceId: 'trace-503',
            analysisId: COMPLETED_ANALYSIS.id,
            retryable: true,
            retryAfterSeconds: 60,
          },
          503,
          { 'Retry-After': '60' },
        );
      }
      return jsonResponse(createHistoryResponse([]));
    });

    renderDeepChart();
    const input = screen.getByLabelText(/Selecionar imagem de gráfico/i);
    fireEvent.change(input, {
      target: { files: [new File([new Uint8Array([137, 80, 78, 71])], 'btc.png', { type: 'image/png' })] },
    });

    await user.click(screen.getByRole('button', { name: 'Gerar leitura' }));

    expect(await screen.findByText(/Limite Temporário da IA Gratuita Atingido/i)).toBeInTheDocument();
    expect(screen.getByText(/Nova tentativa sugerida em 60s/i)).toBeInTheDocument();
    // Image preview MUST remain visible!
    expect(screen.getByAltText(/Pré-visualização do gráfico/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Tentar novamente' }));

    expect(await screen.findByText('Leitura técnica estruturada')).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledWith(
      `/api/v1/deep-chart/analyses/${COMPLETED_ANALYSIS.id}/retry`,
      expect.objectContaining({ method: 'POST' }),
    );
  });

  it('opens history drawer, supports individual deletion, and closes on ESC', async () => {
    const user = userEvent.setup();
    let historyItems = [COMPLETED_ANALYSIS];

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = String(input);
      if (init?.method === 'DELETE' && url.includes(COMPLETED_ANALYSIS.id)) {
        historyItems = [];
        return jsonResponse(null, 204);
      }
      return jsonResponse(createHistoryResponse(historyItems));
    });

    renderDeepChart();
    await user.click(screen.getByRole('button', { name: /Histórico/i }));

    const drawer = await screen.findByRole('dialog', {
      name: 'Histórico recente de análises Deep Chart',
    });
    expect(within(drawer).getByText(/BTC\/USD · 1D/i)).toBeInTheDocument();

    await user.click(within(drawer).getByRole('button', { name: /Excluir análise BTC\/USD/i }));

    await waitFor(() => {
      expect(within(drawer).getByText(/Nenhuma análise salva ainda/i)).toBeInTheDocument();
    });

    await user.keyboard('{Escape}');
    expect(
      screen.queryByRole('dialog', { name: 'Histórico recente de análises Deep Chart' }),
    ).not.toBeInTheDocument();
  });
});
