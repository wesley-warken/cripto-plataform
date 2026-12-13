import { Check, Plus, RotateCcw, Trash2, X } from 'lucide-react';
import { useEffect, useId, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import Counter from '@/shared/components/reactbits/Counter';
import { cn } from '@/shared/utils/cn';
import {
  FILTER_OPERATOR_LABELS,
  VIEW_FILTER_FIELDS,
  getRadarTabDefinition,
  type FilterFieldOption,
  type FilterOperator,
  type RadarFilterCondition,
  type RadarFilterableColumnMetadata,
  type RadarViewId,
} from '../api/radarTypes';

export interface RadarFilterModalProps {
  open: boolean;
  viewId: RadarViewId;
  initialConditions: RadarFilterCondition[];
  metadataColumns?: RadarFilterableColumnMetadata[];
  onApply: (conditions: RadarFilterCondition[]) => void;
  onClear: () => void;
  onClose: () => void;
  returnFocusTo?: React.RefObject<HTMLButtonElement | null>;
}

interface QuickPreset {
  id: string;
  label: string;
  conditions: Array<{
    field: string;
    operator: FilterOperator;
    value: string | string[];
  }>;
}

const VIEW_QUICK_PRESETS: Record<RadarViewId, readonly QuickPreset[]> = {
  'btc-alt': [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'outperform-btc-1d', label: 'Superando BTC 1D (>= 5%)', conditions: [{ field: 'btcRel1d', operator: 'GTE', value: '5' }] },
    { id: 'outperform-btc-30d', label: 'Superando BTC 30D (>= 15%)', conditions: [{ field: 'btcRel30d', operator: 'GTE', value: '15' }] },
  ],
  performance: [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'perf-pos-1d', label: 'Performance 1D Positiva (> 0%)', conditions: [{ field: 'perf1d', operator: 'GT', value: '0' }] },
    { id: 'trend-short-up', label: 'Tendência Curto Prazo Alta ou Alta Forte', conditions: [{ field: 'trendShortTerm', operator: 'IN', value: ['ALTA', 'ALTA_FORTE'] }] },
  ],
  trends: [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'short-up', label: 'Curto Prazo em Alta / Alta Forte', conditions: [{ field: 'trendShortTerm', operator: 'IN', value: ['ALTA', 'ALTA_FORTE'] }] },
    { id: 'medium-up', label: 'Médio Prazo em Alta / Alta Forte', conditions: [{ field: 'trendMediumTerm', operator: 'IN', value: ['ALTA', 'ALTA_FORTE'] }] },
  ],
  rsi: [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'rsi-neutral-4h', label: 'RSI 4h em faixa neutra (45 a 55)', conditions: [{ field: 'rsi4h', operator: 'GTE', value: '45' }, { field: 'rsi4h', operator: 'LTE', value: '55' }] },
    { id: 'rsi-oversold-1d', label: 'RSI 1D Sobrevendido (< 30)', conditions: [{ field: 'rsi1d', operator: 'LT', value: '30' }] },
  ],
  stochastic: [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'stoch-fast-os', label: 'Estocástico Rápido Sobrevendido', conditions: [{ field: 'stochFastStatus', operator: 'EQ', value: 'SOBREVENDIDO' }] },
    { id: 'stoch-slow-os', label: 'Estocástico Lento Sobrevendido', conditions: [{ field: 'stochSlowStatus', operator: 'EQ', value: 'SOBREVENDIDO' }] },
  ],
  supertrend: [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'st-4h-up', label: 'Supertrend 4h em Alta', conditions: [{ field: 'supertrend4hDir', operator: 'EQ', value: 'ALTA' }] },
    { id: 'st-1d-up', label: 'Supertrend 1D em Alta', conditions: [{ field: 'supertrend1dDir', operator: 'EQ', value: 'ALTA' }] },
  ],
  'attention-volume': [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'vol-2x', label: 'Razão Volume >= 2.0x', conditions: [{ field: 'attentionVolumeRatio', operator: 'GTE', value: '2.0' }] },
    { id: 'vol-pos', label: 'Direção Positiva', conditions: [{ field: 'attentionVolumeDirection', operator: 'EQ', value: 'POSITIVO' }] },
  ],
  macd: [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'macd-pos', label: 'MACD Positivo', conditions: [{ field: 'macdStatus', operator: 'EQ', value: 'POSITIVO' }] },
  ],
  bollinger: [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'bb-above-upper', label: 'Acima da Banda Superior', conditions: [{ field: 'bbUpperPosition', operator: 'EQ', value: 'ACIMA' }] },
    { id: 'bb-below-lower', label: 'Abaixo da Banda Inferior', conditions: [{ field: 'bbLowerPosition', operator: 'EQ', value: 'ABAIXO' }] },
  ],
  sma: [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'sma-9-50', label: 'SMA 9 Acima da SMA 50', conditions: [{ field: 'ma9Vs50', operator: 'EQ', value: 'ACIMA' }] },
    { id: 'ema-12-50-1d', label: 'EMA 12 Acima da EMA 50 (1D)', conditions: [{ field: 'ema12Vs50_1d', operator: 'EQ', value: 'ACIMA' }] },
  ],
  ema: [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'ema-9-50', label: 'EMA 9 Acima da EMA 50', conditions: [{ field: 'ma9Vs50', operator: 'EQ', value: 'ACIMA' }] },
    { id: 'ema-12-50-1d', label: 'EMA 12 Acima da EMA 50 (1D)', conditions: [{ field: 'ema12Vs50_1d', operator: 'EQ', value: 'ACIMA' }] },
  ],
  'support-resistance': [
    { id: 'top100', label: 'Top 100 Market Cap (Rank <= 100)', conditions: [{ field: 'rank', operator: 'LTE', value: '100' }] },
    { id: 'price-above-1', label: 'Preço >= 1.00', conditions: [{ field: 'currentPrice', operator: 'GTE', value: '1.00' }] },
  ],
};

function resolveFieldOptions(
  viewId: RadarViewId,
  metadataColumns?: RadarFilterableColumnMetadata[],
): readonly FilterFieldOption[] {
  const staticOptions = VIEW_FILTER_FIELDS[viewId];
  if (!metadataColumns || metadataColumns.length === 0) {
    return staticOptions;
  }
  return metadataColumns.map((col) => {
    const match = staticOptions.find((opt) => opt.field === col.field);
    return {
      field: col.field,
      label: col.label || match?.label || col.field,
      valueType: col.valueType,
      allowedOperators: col.allowedOperators.length > 0 ? col.allowedOperators : (match?.allowedOperators ?? ['EQ']),
      allowedValues: col.allowedValues
        ? col.allowedValues.map((v) => ({
            value: v,
            label: match?.allowedValues?.find((av) => av.value === v)?.label ?? v,
          }))
        : match?.allowedValues,
      placeholder: match?.placeholder,
    };
  });
}

let conditionCounter = 1;
function createConditionId(): string {
  conditionCounter += 1;
  return `cond-${Date.now()}-${conditionCounter}`;
}

function defaultValueForField(field: FilterFieldOption): string {
  if (field.valueType === 'ENUM' && field.allowedValues && field.allowedValues.length > 0) {
    return field.allowedValues[0].value;
  }
  return '';
}

function isPresetActive(preset: QuickPreset, draft: RadarFilterCondition[]): boolean {
  return preset.conditions.every((pc) =>
    draft.some(
      (dc) =>
        dc.field === pc.field &&
        dc.operator === pc.operator &&
        JSON.stringify(dc.value) === JSON.stringify(pc.value),
    ),
  );
}

export function RadarFilterModal({
  open,
  viewId,
  initialConditions,
  metadataColumns,
  onApply,
  onClear,
  onClose,
  returnFocusTo,
}: RadarFilterModalProps) {
  const titleId = useId();
  const dialogRef = useRef<HTMLDivElement>(null);
  const fieldOptions = resolveFieldOptions(viewId, metadataColumns);
  const presets = VIEW_QUICK_PRESETS[viewId];
  const tabDef = getRadarTabDefinition(viewId);

  const [draft, setDraft] = useState<RadarFilterCondition[]>(initialConditions);
  const [validationError, setValidationError] = useState<string | null>(null);

  useEffect(() => {
    if (open) {
      setDraft(initialConditions);
      setValidationError(null);
    }
  }, [open, initialConditions]);

  // Focus trap + ESC close + focus restoration
  useEffect(() => {
    if (!open) {
      return;
    }

    const dialog = dialogRef.current;
    const focusableSelector =
      'button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

    const firstFocusable = dialog?.querySelector<HTMLElement>(focusableSelector);
    firstFocusable?.focus();

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.preventDefault();
        onClose();
        return;
      }

      if (event.key === 'Tab' && dialog) {
        const focusables = Array.from(dialog.querySelectorAll<HTMLElement>(focusableSelector));
        if (focusables.length === 0) {
          return;
        }
        const first = focusables[0];
        const last = focusables[focusables.length - 1];
        if (event.shiftKey && document.activeElement === first) {
          event.preventDefault();
          last.focus();
        } else if (!event.shiftKey && document.activeElement === last) {
          event.preventDefault();
          first.focus();
        }
      }
    }

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
      returnFocusTo?.current?.focus();
    };
  }, [open, onClose, returnFocusTo]);

  if (!open) {
    return null;
  }

  function handleTogglePreset(preset: QuickPreset) {
    setValidationError(null);
    const active = isPresetActive(preset, draft);
    if (active) {
      setDraft((prev) =>
        prev.filter(
          (dc) =>
            !preset.conditions.some(
              (pc) =>
                dc.field === pc.field &&
                dc.operator === pc.operator &&
                JSON.stringify(dc.value) === JSON.stringify(pc.value),
            ),
        ),
      );
      return;
    }

    setDraft((prev) => [
      ...prev,
      ...preset.conditions.map((pc) => ({
        id: createConditionId(),
        field: pc.field,
        operator: pc.operator,
        value: pc.value,
      })),
    ]);
  }

  function handleAddCondition() {
    setValidationError(null);
    const defaultField = fieldOptions[0];
    if (!defaultField) {
      return;
    }
    setDraft((prev) => [
      ...prev,
      {
        id: createConditionId(),
        field: defaultField.field,
        operator: defaultField.allowedOperators[0] ?? 'EQ',
        value: defaultValueForField(defaultField),
      },
    ]);
  }

  function handleUpdateCondition(
    id: string,
    patch: Partial<Pick<RadarFilterCondition, 'field' | 'operator' | 'value'>>,
  ) {
    setValidationError(null);
    setDraft((prev) =>
      prev.map((cond) => {
        if (cond.id !== id) {
          return cond;
        }
        if (patch.field && patch.field !== cond.field) {
          const nextFieldMeta = fieldOptions.find((opt) => opt.field === patch.field) ?? fieldOptions[0];
          const nextOp = nextFieldMeta.allowedOperators[0] ?? 'EQ';
          return {
            ...cond,
            field: nextFieldMeta.field,
            operator: nextOp,
            value: defaultValueForField(nextFieldMeta),
          };
        }
        if (patch.operator && patch.operator !== cond.operator) {
          const fieldMeta = fieldOptions.find((opt) => opt.field === cond.field);
          if (patch.operator === 'IN') {
            const existing = Array.isArray(cond.value)
              ? cond.value
              : typeof cond.value === 'string' && cond.value
                ? [cond.value]
                : fieldMeta?.allowedValues?.[0]
                  ? [fieldMeta.allowedValues[0].value]
                  : [];
            return { ...cond, operator: patch.operator, value: existing };
          }
          const singleValue = Array.isArray(cond.value)
            ? (cond.value[0] ?? (fieldMeta ? defaultValueForField(fieldMeta) : ''))
            : cond.value;
          return { ...cond, operator: patch.operator, value: singleValue };
        }
        return { ...cond, ...patch };
      }),
    );
  }

  function handleRemoveRow(id: string) {
    setValidationError(null);
    setDraft((prev) => prev.filter((c) => c.id !== id));
  }

  function handleClearDraft() {
    setValidationError(null);
    setDraft([]);
    onClear();
  }

  function handleApplyDraft() {
    for (const cond of draft) {
      if (Array.isArray(cond.value)) {
        if (cond.value.length === 0) {
          setValidationError('Selecione ao menos um valor em cada condição de lista.');
          return;
        }
      } else if (typeof cond.value === 'string' && cond.value.trim() === '') {
        setValidationError('Preencha todos os valores antes de aplicar o filtro composto.');
        return;
      }
    }

    const sanitized: RadarFilterCondition[] = draft.map((cond) => ({
      ...cond,
      value: typeof cond.value === 'string' ? cond.value.trim().replace(',', '.') : cond.value,
    }));
    onApply(sanitized);
    onClose();
  }

  const content = (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-canvas/80 p-4"
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          onClose();
        }
      }}
    >
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        className="t-modal is-open flex max-h-[88vh] w-full max-w-2xl flex-col overflow-hidden rounded-[var(--radius-overlay)] border border-line-strong bg-elevated shadow-2xl"
      >
        {/* Header */}
        <div className="flex items-center justify-between gap-3 border-b border-line bg-surface px-5 py-4">
          <div className="flex flex-wrap items-center gap-2.5">
            <h2 id={titleId} className="m-0 text-[18px] font-semibold tracking-[-0.015em] text-ink">
              Filtro composto — {tabDef.label}
            </h2>
            <span className="inline-flex items-center gap-1 rounded-[var(--radius-control)] border border-action/40 bg-action-tint px-2 py-0.5 font-mono text-[13px] font-semibold text-action-strong">
              <Counter
                value={draft.length}
                fontSize={13}
                fontWeight={600}
                intro={false}
                motionBlur={false}
              />
              <span>{draft.length === 1 ? 'regra' : 'regras'}</span>
            </span>
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label="Fechar filtro composto"
            className="inline-flex h-9 w-9 items-center justify-center rounded-[var(--radius-control)] border border-transparent text-muted transition-colors hover:border-line-strong hover:bg-elevated hover:text-ink"
          >
            <X className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
          </button>
        </div>

        {/* Body */}
        <div className="flex-1 space-y-5 overflow-y-auto p-5">
          {/* Quick presets with checkbox-check (.t-check) */}
          <div className="space-y-2.5">
            <p className="m-0 text-[13px] font-medium text-muted">
              Atalhos rápidos para {tabDef.label} (combinados em lógica E / AND)
            </p>
            <div className="flex flex-wrap gap-2">
              {presets.map((preset) => {
                const checked = isPresetActive(preset, draft);
                return (
                  <button
                    key={preset.id}
                    type="button"
                    role="checkbox"
                    aria-checked={checked}
                    onClick={() => handleTogglePreset(preset)}
                    className={cn(
                      'inline-flex min-h-[38px] items-center gap-2 rounded-[var(--radius-control)] border px-3 py-1.5 text-[13px] font-medium transition-colors',
                      checked
                        ? 'border-action bg-action-tint text-action-strong'
                        : 'border-line-strong bg-surface text-ink hover:border-action',
                    )}
                  >
                    <span
                      className={cn(
                        't-check inline-flex h-4 w-4 shrink-0 items-center justify-center rounded-[4px] border',
                        checked
                          ? 'border-action-strong bg-action-strong text-action-ink'
                          : 'border-line-strong bg-elevated text-transparent',
                      )}
                      aria-checked={checked}
                    >
                      <Check className="h-3 w-3" strokeWidth={2.2} aria-hidden="true" />
                    </span>
                    <span>{preset.label}</span>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Composable AND condition rows */}
          <div className="space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="m-0 text-[13px] font-medium text-muted">
                Regras personalizadas (todas devem ser satisfeitas — lógica E / AND)
              </p>
              <button
                type="button"
                onClick={handleAddCondition}
                className="btn btn--secondary min-h-[36px] px-3 text-[13px]"
              >
                <Plus className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                <span>Adicionar condição</span>
              </button>
            </div>

            {draft.length === 0 ? (
              <div className="rounded-[var(--radius-panel)] border border-line bg-surface p-4 text-[14px] text-muted">
                Nenhuma condição selecionada. Marque um atalho rápido acima ou adicione uma regra
                personalizada para filtrar o Top 250.
              </div>
            ) : (
              <div className="space-y-2.5">
                {draft.map((cond, idx) => {
                  const fieldMeta =
                    fieldOptions.find((f) => f.field === cond.field) ?? fieldOptions[0];
                  const operators = fieldMeta?.allowedOperators ?? ['EQ'];

                  return (
                    <div
                      key={cond.id}
                      className="flex flex-col gap-2 rounded-[var(--radius-panel)] border border-line bg-surface p-3 sm:flex-row sm:items-center"
                    >
                      <span className="w-8 shrink-0 font-mono text-[13px] font-semibold text-action-strong">
                        {idx === 0 ? 'SE' : 'E'}
                      </span>

                      <select
                        aria-label={`Campo da condição ${idx + 1}`}
                        value={cond.field}
                        onChange={(e) => handleUpdateCondition(cond.id, { field: e.target.value })}
                        className="min-h-[38px] flex-1 rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 text-[13px] text-ink"
                      >
                        {fieldOptions.map((opt) => (
                          <option key={opt.field} value={opt.field} className="bg-elevated text-ink">
                            {opt.label}
                          </option>
                        ))}
                      </select>

                      <select
                        aria-label={`Operador da condição ${idx + 1}`}
                        value={cond.operator}
                        onChange={(e) =>
                          handleUpdateCondition(cond.id, {
                            operator: e.target.value as FilterOperator,
                          })
                        }
                        className="min-h-[38px] rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 text-[13px] text-ink sm:w-[155px]"
                      >
                        {operators.map((op) => (
                          <option key={op} value={op} className="bg-elevated text-ink">
                            {FILTER_OPERATOR_LABELS[op]}
                          </option>
                        ))}
                      </select>

                      {fieldMeta?.valueType === 'ENUM' && fieldMeta.allowedValues ? (
                        cond.operator === 'IN' ? (
                          <div className="flex flex-1 flex-wrap gap-1.5">
                            {fieldMeta.allowedValues.map((opt) => {
                              const arr = Array.isArray(cond.value) ? cond.value : [];
                              const selected = arr.includes(opt.value);
                              return (
                                <button
                                  key={opt.value}
                                  type="button"
                                  role="checkbox"
                                  aria-checked={selected}
                                  onClick={() => {
                                    const next = selected
                                      ? arr.filter((v) => v !== opt.value)
                                      : [...arr, opt.value];
                                    handleUpdateCondition(cond.id, { value: next });
                                  }}
                                  className={cn(
                                    'rounded-[var(--radius-control)] border px-2 py-1 text-[13px] font-medium transition-colors',
                                    selected
                                      ? 'border-action bg-action-tint text-action-strong'
                                      : 'border-line-strong bg-elevated text-muted hover:text-ink',
                                  )}
                                >
                                  {opt.label}
                                </button>
                              );
                            })}
                          </div>
                        ) : (
                          <select
                            aria-label={`Valor da condição ${idx + 1}`}
                            value={typeof cond.value === 'string' ? cond.value : ''}
                            onChange={(e) =>
                              handleUpdateCondition(cond.id, { value: e.target.value })
                            }
                            className="min-h-[38px] flex-1 rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 text-[13px] text-ink"
                          >
                            {fieldMeta.allowedValues.map((opt) => (
                              <option
                                key={opt.value}
                                value={opt.value}
                                className="bg-elevated text-ink"
                              >
                                {opt.label}
                              </option>
                            ))}
                          </select>
                        )
                      ) : (
                        <input
                          type="text"
                          inputMode="decimal"
                          aria-label={`Valor da condição ${idx + 1}`}
                          value={typeof cond.value === 'string' ? cond.value : ''}
                          onChange={(e) =>
                            handleUpdateCondition(cond.id, { value: e.target.value })
                          }
                          placeholder={fieldMeta?.placeholder ?? 'Valor decimal'}
                          className="tabular-nums-mono min-h-[38px] flex-1 rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 text-[13px] text-ink placeholder:text-muted"
                        />
                      )}

                      <button
                        type="button"
                        onClick={() => handleRemoveRow(cond.id)}
                        aria-label={`Excluir condição ${idx + 1}`}
                        className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-[var(--radius-control)] border border-transparent text-muted transition-colors hover:border-down/40 hover:bg-elevated hover:text-down-text"
                      >
                        <Trash2 className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                      </button>
                    </div>
                  );
                })}
              </div>
            )}

            {validationError ? (
              <p role="alert" className="m-0 text-[13px] font-medium text-down-text">
                {validationError}
              </p>
            ) : null}
          </div>
        </div>

        {/* Footer */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line bg-surface px-5 py-3.5">
          <button
            type="button"
            onClick={handleClearDraft}
            className="btn btn--secondary"
          >
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Limpar</span>
          </button>

          <div className="flex items-center gap-2">
            <button type="button" onClick={onClose} className="btn btn--secondary">
              Cancelar
            </button>
            <button type="button" onClick={handleApplyDraft} className="btn btn--primary">
              Aplicar
            </button>
          </div>
        </div>
      </div>
    </div>
  );

  return createPortal(content, document.body);
}
