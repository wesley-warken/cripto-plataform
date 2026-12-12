import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { History, Plus } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { deepChartApi } from '@/shared/api/client';
import { isApiProblemError, normalizeUnknownError } from '@/shared/api/problemDetail';
import type {
  DeepChartAnalysisResponse,
  DeepChartMarketHint,
  ProblemDetail,
} from '@/shared/api/types';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import Counter from '@/shared/components/reactbits/Counter';
import { AnalysisHistoryList } from './AnalysisHistoryList';
import { AnalysisResultPanel } from './AnalysisResultPanel';
import { QuotaRetryBanner } from './QuotaRetryBanner';
import { SecureChartUploader } from './SecureChartUploader';

interface QuotaFailureState {
  status: number;
  title: string;
  detail: string;
  analysisId: string | null;
  retryAfterSeconds: number | null;
}

export function DeepChartPage() {
  const { displayTimezone } = useCurrency();
  const queryClient = useQueryClient();

  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [localPreviewUrl, setLocalPreviewUrl] = useState<string | null>(null);
  const [marketHint, setMarketHint] = useState<DeepChartMarketHint>('AUTO');
  const [activeAnalysis, setActiveAnalysis] = useState<DeepChartAnalysisResponse | null>(null);
  const [validationProblem, setValidationProblem] = useState<ProblemDetail | null>(null);
  const [quotaFailure, setQuotaFailure] = useState<QuotaFailureState | null>(null);
  const [shakeKey, setShakeKey] = useState(0);
  const [historyOpen, setHistoryOpen] = useState(false);
  const [deletingId, setDeletingId] = useState<string | null>(null);

  const objectUrlRef = useRef<string | null>(null);

  const revokeLocalPreview = () => {
    if (objectUrlRef.current) {
      URL.revokeObjectURL(objectUrlRef.current);
      objectUrlRef.current = null;
    }
  };

  useEffect(() => {
    return () => {
      revokeLocalPreview();
    };
  }, []);

  const historyQuery = useQuery({
    queryKey: ['deep-chart', 'history'],
    queryFn: ({ signal }) => deepChartApi.listHistory(0, 25, { signal }),
    staleTime: 30_000,
  });

  const createMutation = useMutation({
    mutationFn: ({ file, hint }: { file: File; hint: DeepChartMarketHint }) =>
      deepChartApi.createAnalysis(file, hint),
    onSuccess: (analysis) => {
      setValidationProblem(null);
      setQuotaFailure(null);
      setActiveAnalysis(analysis);
      void queryClient.invalidateQueries({ queryKey: ['deep-chart', 'history'] });
    },
    onError: (error) => {
      if (isApiProblemError(error) && (error.status === 503 || error.status === 429)) {
        // Preserve image preview & existing history on 503/429 (FR-016 / Clarification #3)
        setValidationProblem(null);
        setQuotaFailure({
          status: error.status,
          title: error.problem.title,
          detail: error.problem.detail,
          analysisId: error.problem.analysisId ?? null,
          retryAfterSeconds: error.retryAfterSeconds,
        });
        void queryClient.invalidateQueries({ queryKey: ['deep-chart', 'history'] });
        return;
      }

      setQuotaFailure(null);
      setValidationProblem(normalizeUnknownError(error));
      setShakeKey((k) => k + 1);
    },
  });

  const retryMutation = useMutation({
    mutationFn: async () => {
      if (quotaFailure?.analysisId) {
        return deepChartApi.retryAnalysis(quotaFailure.analysisId);
      }
      if (selectedFile) {
        return deepChartApi.createAnalysis(selectedFile, marketHint);
      }
      throw new Error('Nenhuma imagem disponível para nova tentativa.');
    },
    onSuccess: (analysis) => {
      setQuotaFailure(null);
      setValidationProblem(null);
      setActiveAnalysis(analysis);
      void queryClient.invalidateQueries({ queryKey: ['deep-chart', 'history'] });
    },
    onError: (error) => {
      if (isApiProblemError(error) && (error.status === 503 || error.status === 429)) {
        setQuotaFailure({
          status: error.status,
          title: error.problem.title,
          detail: error.problem.detail,
          analysisId: error.problem.analysisId ?? quotaFailure?.analysisId ?? null,
          retryAfterSeconds: error.retryAfterSeconds,
        });
        return;
      }
      setQuotaFailure(null);
      setValidationProblem(normalizeUnknownError(error));
      setShakeKey((k) => k + 1);
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => deepChartApi.deleteAnalysis(id),
    onMutate: (id) => {
      setDeletingId(id);
    },
    onSuccess: (_data, deletedId) => {
      if (activeAnalysis?.id === deletedId) {
        setActiveAnalysis(null);
      }
      void queryClient.invalidateQueries({ queryKey: ['deep-chart', 'history'] });
    },
    onError: (error) => {
      setValidationProblem(normalizeUnknownError(error));
      setShakeKey((k) => k + 1);
    },
    onSettled: () => {
      setDeletingId(null);
    },
  });

  const handleFileAccepted = (file: File) => {
    revokeLocalPreview();
    const url = URL.createObjectURL(file);
    objectUrlRef.current = url;
    setSelectedFile(file);
    setLocalPreviewUrl(url);
    setActiveAnalysis(null);
    setQuotaFailure(null);
    setValidationProblem(null);
  };

  const handleResetToNewAnalysis = () => {
    revokeLocalPreview();
    setSelectedFile(null);
    setLocalPreviewUrl(null);
    setActiveAnalysis(null);
    setQuotaFailure(null);
    setValidationProblem(null);
  };

  const handleSelectHistoryItem = (item: DeepChartAnalysisResponse) => {
    revokeLocalPreview();
    setSelectedFile(null);
    setLocalPreviewUrl(null);
    setValidationProblem(null);
    if (item.status === 'FAILED_AI_QUOTA' || item.status === 'FAILED_PROVIDER') {
      setActiveAnalysis(null);
      setQuotaFailure({
        status: 503,
        title: 'Análise pendente de nova tentativa',
        detail:
          'A imagem sanitizada permanece preservada. Clique em Tentar novamente para gerar a leitura.',
        analysisId: item.id,
        retryAfterSeconds: null,
      });
    } else {
      setQuotaFailure(null);
      setActiveAnalysis(item);
    }
  };

  const effectivePreviewUrl = localPreviewUrl ?? activeAnalysis?.previewImageUrl ?? null;
  const isBusy = createMutation.isPending || retryMutation.isPending;
  const historyItems = historyQuery.data?.items ?? [];
  const historyError = historyQuery.error ? normalizeUnknownError(historyQuery.error) : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="space-y-1">
          <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">
            Deep Chart
          </h1>
          <p className="m-0 text-[14px] text-muted">
            Leitura técnica automatizada sob demanda a partir de capturas de gráficos de
            criptomoedas ou ações.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {activeAnalysis || effectivePreviewUrl ? (
            <button
              type="button"
              onClick={handleResetToNewAnalysis}
              disabled={isBusy}
              className="btn btn--secondary"
            >
              <Plus className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Nova análise</span>
            </button>
          ) : null}

          <button
            type="button"
            onClick={() => setHistoryOpen(true)}
            className="btn btn--secondary"
          >
            <History className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Histórico</span>
            <span className="tabular-nums-mono inline-flex items-center rounded-[var(--radius-control)] border border-line bg-surface px-1.5 py-0.5 text-[13px] font-semibold text-ink">
              <Counter value={historyItems.length} fontSize={13} tabular />
            </span>
          </button>
        </div>
      </div>

      {quotaFailure ? (
        <QuotaRetryBanner
          status={quotaFailure.status}
          title={quotaFailure.title}
          detail={quotaFailure.detail}
          retryAfterSeconds={quotaFailure.retryAfterSeconds}
          onRetry={() => retryMutation.mutate()}
          isRetrying={retryMutation.isPending}
        />
      ) : null}

      <div className="grid gap-6 lg:grid-cols-12">
        <div className={activeAnalysis || isBusy ? 'lg:col-span-5' : 'lg:col-span-12'}>
          <SecureChartUploader
            selectedFile={selectedFile}
            previewUrl={effectivePreviewUrl}
            marketHint={marketHint}
            onMarketHintChange={setMarketHint}
            onFileAccepted={handleFileAccepted}
            onClearFile={handleResetToNewAnalysis}
            onSubmitAnalysis={() => {
              if (selectedFile) {
                createMutation.mutate({ file: selectedFile, hint: marketHint });
              }
            }}
            isSubmitting={isBusy}
            validationProblem={validationProblem}
            onValidationProblem={(problem) => {
              setValidationProblem(problem);
              if (problem) {
                setShakeKey((k) => k + 1);
              }
            }}
            shakeKey={shakeKey}
          />
        </div>

        {activeAnalysis || isBusy ? (
          <div className="lg:col-span-7">
            <AnalysisResultPanel
              analysis={activeAnalysis}
              isProcessing={isBusy}
              timezone={displayTimezone}
              onNewAnalysis={handleResetToNewAnalysis}
            />
          </div>
        ) : null}
      </div>

      {!activeAnalysis && !isBusy ? <NonAdvisoryNotice variant="banner" /> : null}

      <AnalysisHistoryList
        open={historyOpen}
        onClose={() => setHistoryOpen(false)}
        items={historyItems}
        activeId={activeAnalysis?.id ?? null}
        loading={historyQuery.isLoading}
        error={historyError}
        deletingId={deletingId}
        timezone={displayTimezone}
        onSelect={handleSelectHistoryItem}
        onDelete={(id) => deleteMutation.mutate(id)}
        onNewAnalysis={handleResetToNewAnalysis}
      />
    </div>
  );
}

export default DeepChartPage;
