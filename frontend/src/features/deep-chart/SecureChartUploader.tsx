import { ImageUp, RefreshCw, ShieldAlert, UploadCloud } from 'lucide-react';
import {
  Suspense,
  lazy,
  useEffect,
  useId,
  useRef,
  useState,
  type ChangeEvent,
  type DragEvent,
} from 'react';
import type { DeepChartMarketHint, ProblemDetail } from '@/shared/api/types';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import GlareHover from '@/shared/components/reactbits/GlareHover';
import { cn } from '@/shared/utils/cn';

const LazyDotGrid = lazy(() => import('@/shared/components/reactbits/DotGrid'));

export const MAX_CHART_FILE_BYTES = 10 * 1024 * 1024; // 10 MB hard limit
export const ACCEPTED_CHART_MIME_TYPES = ['image/png', 'image/jpeg', 'image/webp'] as const;

const ALLOWED_EXTENSIONS = /\.(png|jpe?g|webp)$/i;
const SVG_EXTENSION = /\.svgz?$/i;

export interface ChartFileValidationResult {
  valid: boolean;
  problem?: ProblemDetail;
}

export function validateChartFile(file: File): ChartFileValidationResult {
  const mime = (file.type || '').toLowerCase();
  const name = file.name || '';

  if (mime === 'image/svg+xml' || SVG_EXTENSION.test(name)) {
    return {
      valid: false,
      problem: {
        type: 'https://cryptostocks.local/errors/unsupported-media-type',
        title: 'Formato SVG bloqueado por segurança',
        status: 415,
        detail:
          'Arquivos SVG são bloqueados por segurança. Envie uma captura de tela real em PNG, JPEG ou WebP de até 10 MB.',
        code: 'UNSUPPORTED_MEDIA_TYPE',
        timestamp: new Date().toISOString(),
        traceId: 'client-precheck',
        violations: [{ field: 'file', message: 'Formato SVG não permitido.' }],
      },
    };
  }

  const mimeAllowed = ACCEPTED_CHART_MIME_TYPES.includes(
    mime as (typeof ACCEPTED_CHART_MIME_TYPES)[number],
  );
  const extAllowed = ALLOWED_EXTENSIONS.test(name);

  if (!mimeAllowed && !(mime === '' && extAllowed)) {
    return {
      valid: false,
      problem: {
        type: 'https://cryptostocks.local/errors/unsupported-media-type',
        title: 'Formato de imagem não suportado',
        status: 415,
        detail:
          'Envie apenas imagens válidas nos formatos PNG, JPEG ou WebP (máximo 10 MB). Arquivos SVG, HTML ou PDF são rejeitados.',
        code: 'UNSUPPORTED_MEDIA_TYPE',
        timestamp: new Date().toISOString(),
        traceId: 'client-precheck',
        violations: [{ field: 'file', message: 'Aceitos: PNG, JPEG ou WebP.' }],
      },
    };
  }

  if (file.size <= 0) {
    return {
      valid: false,
      problem: {
        type: 'https://cryptostocks.local/errors/invalid-image-content',
        title: 'Arquivo vazio',
        status: 422,
        detail: 'O arquivo selecionado está vazio. Escolha uma captura legível de gráfico.',
        code: 'INVALID_IMAGE_CONTENT',
        timestamp: new Date().toISOString(),
        traceId: 'client-precheck',
      },
    };
  }

  if (file.size > MAX_CHART_FILE_BYTES) {
    return {
      valid: false,
      problem: {
        type: 'https://cryptostocks.local/errors/payload-too-large',
        title: 'Arquivo acima do limite permitido',
        status: 413,
        detail:
          'O arquivo enviado excede o limite máximo de 10 MB. Reduza a resolução ou envie uma captura PNG, JPEG ou WebP de até 10 MB.',
        code: 'PAYLOAD_TOO_LARGE',
        timestamp: new Date().toISOString(),
        traceId: 'client-precheck',
        violations: [{ field: 'file', message: 'Tamanho máximo permitido: 10 MB.' }],
      },
    };
  }

  return { valid: true };
}

export interface SecureChartUploaderProps {
  selectedFile: File | null;
  previewUrl: string | null;
  marketHint: DeepChartMarketHint;
  onMarketHintChange: (hint: DeepChartMarketHint) => void;
  onFileAccepted: (file: File) => void;
  onClearFile: () => void;
  onSubmitAnalysis: () => void;
  isSubmitting: boolean;
  validationProblem: ProblemDetail | null;
  onValidationProblem: (problem: ProblemDetail | null) => void;
  shakeKey?: number;
}

const MARKET_HINT_OPTIONS: Array<{ value: DeepChartMarketHint; label: string }> = [
  { value: 'AUTO', label: 'Detectar automaticamente' },
  { value: 'CRYPTO', label: 'Criptomoeda' },
  { value: 'STOCK', label: 'Ação / ETF' },
];

export function SecureChartUploader({
  selectedFile,
  previewUrl,
  marketHint,
  onMarketHintChange,
  onFileAccepted,
  onClearFile,
  onSubmitAnalysis,
  isSubmitting,
  validationProblem,
  onValidationProblem,
  shakeKey = 0,
}: SecureChartUploaderProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const inputId = useId();
  const [isDragging, setIsDragging] = useState(false);
  const [prefersReducedMotion, setPrefersReducedMotion] = useState(false);

  useEffect(() => {
    if (typeof window === 'undefined' || !window.matchMedia) {
      return;
    }
    const mq = window.matchMedia('(prefers-reduced-motion: reduce)');
    setPrefersReducedMotion(mq.matches);
    const handler = (event: MediaQueryListEvent) => setPrefersReducedMotion(event.matches);
    mq.addEventListener?.('change', handler);
    return () => mq.removeEventListener?.('change', handler);
  }, []);

  const processFile = (file: File | undefined | null) => {
    if (!file) {
      return;
    }
    const result = validateChartFile(file);
    if (!result.valid && result.problem) {
      onValidationProblem(result.problem);
      return;
    }
    onValidationProblem(null);
    onFileAccepted(file);
  };

  const handleInputChange = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    processFile(file);
    event.target.value = '';
  };

  const handleDrop = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    setIsDragging(false);
    const file = event.dataTransfer.files?.[0];
    processFile(file);
  };

  const isEmptyState = !previewUrl;

  return (
    <section aria-label="Envio seguro de captura de gráfico" className="space-y-4">
      <div
        onDragOver={(event) => {
          event.preventDefault();
          setIsDragging(true);
        }}
        onDragLeave={() => setIsDragging(false)}
        onDrop={handleDrop}
        className={cn(
          'panel-surface relative overflow-hidden p-6 transition-colors',
          isDragging && 'border-action bg-action-tint/30',
        )}
      >
        {/* DotGrid-TS-TW strictly restricted to the empty dropzone state, paused/omitted under prefers-reduced-motion */}
        {isEmptyState && !prefersReducedMotion ? (
          <div
            aria-hidden="true"
            data-testid="deep-chart-dotgrid-backdrop"
            className="pointer-events-none absolute inset-0 z-0 opacity-35"
          >
            <Suspense fallback={null}>
              <LazyDotGrid
                dotSize={4}
                gap={22}
                baseColor="#1e293b"
                activeColor="#10b981"
                opacity={0.75}
                mouseInteraction={false}
                clickShock={false}
              />
            </Suspense>
          </div>
        ) : null}

        <div className="relative z-10 space-y-5">
          <input
            ref={inputRef}
            id={inputId}
            type="file"
            accept="image/png,image/jpeg,image/webp"
            onChange={handleInputChange}
            className="sr-only"
            aria-label="Selecionar imagem de gráfico (PNG, JPEG ou WebP até 10 MB)"
          />

          {isEmptyState ? (
            <div className="flex flex-col items-center justify-center gap-4 rounded-[var(--radius-panel)] border border-dashed border-line-strong bg-surface/90 px-6 py-10 text-center">
              <span className="inline-flex h-12 w-12 items-center justify-center rounded-[var(--radius-panel)] border border-action/40 bg-action-tint text-action-strong">
                <UploadCloud className="h-6 w-6" strokeWidth={1.5} aria-hidden="true" />
              </span>

              <div className="space-y-1.5">
                <h2 className="m-0 text-[18px] font-semibold text-ink">
                  Arraste uma captura de gráfico ou selecione um arquivo
                </h2>
                <p className="m-0 text-[14px] text-muted">
                  Formatos aceitos:{' '}
                  <span className="tabular-nums-mono font-medium text-ink">PNG, JPEG ou WebP</span>{' '}
                  · Tamanho máximo:{' '}
                  <span className="tabular-nums-mono font-medium text-ink">10 MB</span>
                </p>
                <p className="m-0 inline-flex items-center gap-1.5 text-[13px] text-muted">
                  <ShieldAlert className="h-3.5 w-3.5 text-info" strokeWidth={1.5} aria-hidden="true" />
                  <span>SVG bloqueado por segurança · Metadados EXIF removidos automaticamente</span>
                </p>
              </div>

              <GlareHover
                width="auto"
                height="auto"
                background="transparent"
                borderRadius="6px"
                borderColor="transparent"
                glareColor="#34d399"
                glareOpacity={0.22}
                className="inline-block"
              >
                <button
                  type="button"
                  onClick={() => inputRef.current?.click()}
                  className="btn btn--primary"
                >
                  <ImageUp className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                  <span>Selecionar imagem</span>
                </button>
              </GlareHover>
            </div>
          ) : (
            <div className="space-y-4">
              <div className="overflow-hidden rounded-[var(--radius-panel)] border border-line bg-canvas">
                <img
                  src={previewUrl}
                  alt="Pré-visualização do gráfico enviado para leitura técnica"
                  className="max-h-[380px] w-full object-contain"
                />
              </div>

              <div className="flex flex-wrap items-center justify-between gap-3 text-[13px] text-muted">
                <span className="tabular-nums-mono truncate font-medium text-ink">
                  {selectedFile
                    ? `${selectedFile.name} · ${(selectedFile.size / (1024 * 1024)).toFixed(2)} MB`
                    : 'Imagem sanitizada preservada'}
                </span>

                <div className="flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    onClick={() => inputRef.current?.click()}
                    disabled={isSubmitting}
                    className="btn btn--secondary min-h-[38px]"
                  >
                    <span>Trocar imagem</span>
                  </button>
                  <button
                    type="button"
                    onClick={onClearFile}
                    disabled={isSubmitting}
                    className="btn btn--secondary min-h-[38px]"
                  >
                    <span>Remover</span>
                  </button>
                </div>
              </div>
            </div>
          )}

          <div className="flex flex-wrap items-end justify-between gap-4 border-t border-line pt-4">
            <fieldset className="m-0 border-0 p-0">
              <legend className="mb-2 text-[13px] font-medium text-muted">
                Contexto do mercado (opcional)
              </legend>
              <div className="flex flex-wrap gap-2">
                {MARKET_HINT_OPTIONS.map((option) => {
                  const active = marketHint === option.value;
                  return (
                    <button
                      key={option.value}
                      type="button"
                      onClick={() => onMarketHintChange(option.value)}
                      disabled={isSubmitting}
                      aria-pressed={active}
                      className={cn(
                        'min-h-[38px] rounded-[var(--radius-control)] border px-3 text-[13px] font-medium transition-colors',
                        active
                          ? 'border-action bg-action-tint text-action-strong'
                          : 'border-line-strong bg-elevated text-ink hover:border-action',
                      )}
                    >
                      {option.label}
                    </button>
                  );
                })}
              </div>
            </fieldset>

            {selectedFile ? (
              <GlareHover
                width="auto"
                height="auto"
                background="transparent"
                borderRadius="6px"
                borderColor="transparent"
                glareColor="#34d399"
                glareOpacity={0.22}
                className="inline-block"
              >
                <button
                  type="button"
                  onClick={onSubmitAnalysis}
                  disabled={isSubmitting}
                  className="btn btn--primary"
                >
                  {isSubmitting ? (
                    <>
                      <RefreshCw className="h-4 w-4 animate-spin" strokeWidth={1.5} aria-hidden="true" />
                      <span>Analisando gráfico...</span>
                    </>
                  ) : (
                    <span>Gerar leitura</span>
                  )}
                </button>
              </GlareHover>
            ) : null}
          </div>
        </div>
      </div>

      <ProblemDetailAlert
        problem={validationProblem}
        shakeKey={shakeKey}
        onDismiss={() => onValidationProblem(null)}
      />
    </section>
  );
}
