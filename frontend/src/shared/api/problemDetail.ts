import type { FieldViolation, ProblemDetail } from './types';

export class ApiProblemError extends Error {
  readonly problem: ProblemDetail;
  readonly retryAfterSeconds: number | null;

  constructor(problem: ProblemDetail, retryAfterSeconds: number | null = null) {
    super(problem.detail || problem.title || 'Erro na requisição');
    this.name = 'ApiProblemError';
    this.problem = problem;
    this.retryAfterSeconds =
      retryAfterSeconds ??
      (typeof problem.retryAfterSeconds === 'number' ? problem.retryAfterSeconds : null);
  }

  get status(): number {
    return this.problem.status;
  }

  get code(): string {
    return this.problem.code;
  }

  get violations(): FieldViolation[] {
    return this.problem.violations ?? [];
  }
}

export function isApiProblemError(error: unknown): error is ApiProblemError {
  return error instanceof ApiProblemError;
}

function parseRetryAfterHeader(headerValue: string | null): number | null {
  if (!headerValue) {
    return null;
  }
  const parsed = Number.parseInt(headerValue, 10);
  if (Number.isFinite(parsed) && parsed > 0) {
    return parsed;
  }
  return null;
}

function isObjectRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function parseViolations(raw: unknown): FieldViolation[] | undefined {
  if (!Array.isArray(raw)) {
    return undefined;
  }
  const violations: FieldViolation[] = [];
  for (const item of raw) {
    if (
      isObjectRecord(item) &&
      typeof item.field === 'string' &&
      typeof item.message === 'string'
    ) {
      violations.push({
        field: item.field,
        message: item.message,
        rejectedValue:
          typeof item.rejectedValue === 'string' || item.rejectedValue === null
            ? item.rejectedValue
            : undefined,
      });
    }
  }
  return violations.length > 0 ? violations : undefined;
}

export async function parseProblemDetailResponse(response: Response): Promise<ApiProblemError> {
  const retryHeader = parseRetryAfterHeader(response.headers.get('Retry-After'));
  const fallbackTitle = defaultTitleForStatus(response.status);
  const fallbackDetail = defaultDetailForStatus(response.status);

  let payload: unknown = null;
  try {
    const text = await response.text();
    if (text.trim().length > 0) {
      payload = JSON.parse(text) as unknown;
    }
  } catch {
    payload = null;
  }

  if (isObjectRecord(payload)) {
    const problem: ProblemDetail = {
      ...payload,
      type: typeof payload.type === 'string' ? payload.type : 'about:blank',
      title: typeof payload.title === 'string' ? payload.title : fallbackTitle,
      status: typeof payload.status === 'number' ? payload.status : response.status,
      detail: typeof payload.detail === 'string' ? payload.detail : fallbackDetail,
      instance: typeof payload.instance === 'string' ? payload.instance : undefined,
      code:
        typeof payload.code === 'string'
          ? payload.code
          : defaultCodeForStatus(response.status),
      timestamp:
        typeof payload.timestamp === 'string'
          ? payload.timestamp
          : new Date().toISOString(),
      traceId: typeof payload.traceId === 'string' ? payload.traceId : 'unavailable',
      violations: parseViolations(payload.violations),
      analysisId: typeof payload.analysisId === 'string' ? payload.analysisId : undefined,
      retryable: typeof payload.retryable === 'boolean' ? payload.retryable : undefined,
      retryAfterSeconds:
        typeof payload.retryAfterSeconds === 'number'
          ? payload.retryAfterSeconds
          : retryHeader ?? undefined,
    };

    return new ApiProblemError(problem, retryHeader ?? problem.retryAfterSeconds ?? null);
  }

  const fallbackProblem: ProblemDetail = {
    type: 'about:blank',
    title: fallbackTitle,
    status: response.status,
    detail: fallbackDetail,
    code: defaultCodeForStatus(response.status),
    timestamp: new Date().toISOString(),
    traceId: 'unavailable',
    retryAfterSeconds: retryHeader ?? undefined,
  };

  return new ApiProblemError(fallbackProblem, retryHeader);
}

export function normalizeUnknownError(error: unknown): ProblemDetail {
  if (isApiProblemError(error)) {
    return error.problem;
  }
  const message =
    error instanceof Error && error.message
      ? error.message
      : 'Não foi possível concluir a solicitação no momento.';
  return {
    type: 'about:blank',
    title: 'Falha de comunicação',
    status: 0,
    detail: message,
    code: 'UPSTREAM_UNAVAILABLE',
    timestamp: new Date().toISOString(),
    traceId: 'client-network',
  };
}

function defaultCodeForStatus(status: number): string {
  switch (status) {
    case 400:
      return 'VALIDATION_ERROR';
    case 404:
      return 'RESOURCE_NOT_FOUND';
    case 409:
      return 'BUSINESS_RULE_VIOLATION';
    case 413:
      return 'PAYLOAD_TOO_LARGE';
    case 415:
      return 'UNSUPPORTED_MEDIA_TYPE';
    case 422:
      return 'INVALID_IMAGE_CONTENT';
    case 429:
      return 'RATE_LIMIT_EXCEEDED';
    case 503:
      return 'UPSTREAM_UNAVAILABLE';
    default:
      return 'UPSTREAM_UNAVAILABLE';
  }
}

function defaultTitleForStatus(status: number): string {
  switch (status) {
    case 400:
    case 422:
      return 'Dados inválidos';
    case 404:
      return 'Recurso não encontrado';
    case 413:
      return 'Arquivo acima do limite permitido';
    case 415:
      return 'Formato de arquivo não suportado';
    case 429:
      return 'Muitas requisições';
    case 503:
      return 'Serviço temporariamente indisponível';
    default:
      return 'Erro ao processar solicitação';
  }
}

function defaultDetailForStatus(status: number): string {
  switch (status) {
    case 413:
      return 'O arquivo enviado excede o limite máximo de 10 MB.';
    case 415:
      return 'Envie apenas imagens válidas nos formatos PNG, JPEG ou WebP.';
    case 429:
      return 'Limite temporário de requisições atingido. Aguarde alguns instantes e tente novamente.';
    case 503:
      return 'O serviço está temporariamente indisponível. Tente novamente em instantes.';
    default:
      return 'Não foi possível concluir a operação. Tente novamente em instantes.';
  }
}
