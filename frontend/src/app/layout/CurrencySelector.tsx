import { Check, ChevronDown, Coins } from 'lucide-react';
import { useEffect, useId, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { useCurrency } from '@/app/providers/CurrencyContext';
import type { CurrencyCode } from '@/shared/api/types';
import { cn } from '@/shared/utils/cn';

const CURRENCY_OPTIONS: Array<{ code: CurrencyCode; label: string; symbol: string }> = [
  { code: 'USD', label: 'Dólar americano (padrão)', symbol: 'US$' },
  { code: 'BRL', label: 'Real brasileiro', symbol: 'R$' },
  { code: 'EUR', label: 'Euro', symbol: '€' },
];

export interface CurrencySelectorProps {
  className?: string;
}

export function CurrencySelector({ className }: CurrencySelectorProps) {
  const { currency, isSyncing, setCurrency } = useCurrency();
  const [open, setOpen] = useState(false);
  const [coords, setCoords] = useState<{ top: number; right: number }>({ top: 60, right: 16 });
  const triggerRef = useRef<HTMLButtonElement>(null);
  const menuRef = useRef<HTMLDivElement>(null);
  const menuId = useId();

  useEffect(() => {
    if (!open) {
      return;
    }

    const updatePosition = () => {
      const rect = triggerRef.current?.getBoundingClientRect();
      if (!rect) return;
      setCoords({
        top: rect.bottom + 6,
        right: Math.max(12, window.innerWidth - rect.right),
      });
    };

    updatePosition();

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setOpen(false);
        triggerRef.current?.focus();
      }
    };

    const handlePointerDown = (event: MouseEvent) => {
      const target = event.target as Node;
      if (
        !triggerRef.current?.contains(target) &&
        !menuRef.current?.contains(target)
      ) {
        setOpen(false);
      }
    };

    window.addEventListener('resize', updatePosition);
    window.addEventListener('scroll', updatePosition, true);
    document.addEventListener('keydown', handleKeyDown);
    document.addEventListener('mousedown', handlePointerDown);

    return () => {
      window.removeEventListener('resize', updatePosition);
      window.removeEventListener('scroll', updatePosition, true);
      document.removeEventListener('keydown', handleKeyDown);
      document.removeEventListener('mousedown', handlePointerDown);
    };
  }, [open]);

  const handleSelect = (nextCurrency: CurrencyCode) => {
    setOpen(false);
    void setCurrency(nextCurrency);
    triggerRef.current?.focus();
  };

  return (
    <>
      <button
        ref={triggerRef}
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        aria-label="Selecionar moeda global"
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={open ? menuId : undefined}
        disabled={isSyncing}
        className={cn(
          'inline-flex min-h-[40px] items-center gap-1.5 rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] font-medium text-ink transition-colors hover:border-action hover:text-action-strong disabled:opacity-60',
          className,
        )}
      >
        <Coins className="h-4 w-4 text-muted" strokeWidth={1.5} aria-hidden="true" />
        <span className="tabular-nums-mono font-semibold">{currency}</span>
        <ChevronDown
          className={cn('h-3.5 w-3.5 text-muted transition-transform', open && 'rotate-180')}
          strokeWidth={1.5}
          aria-hidden="true"
        />
      </button>

      {open && typeof document !== 'undefined'
        ? createPortal(
            <div
              ref={menuRef}
              id={menuId}
              role="listbox"
              aria-label="Moeda global de exibição e cotação"
              data-open="true"
              style={{
                position: 'fixed',
                top: `${coords.top}px`,
                right: `${coords.right}px`,
              }}
              className="t-dropdown z-50 w-64 rounded-[var(--radius-overlay)] border border-line-strong bg-elevated p-1.5 shadow-lg"
            >
              <div className="px-2.5 py-1.5 text-[13px] font-medium text-muted">
                Moeda de exibição e cotação
              </div>
              {CURRENCY_OPTIONS.map((option) => {
                const selected = option.code === currency;
                return (
                  <button
                    key={option.code}
                    type="button"
                    role="option"
                    aria-selected={selected}
                    onClick={() => handleSelect(option.code)}
                    className={cn(
                      'flex min-h-[44px] w-full items-center justify-between gap-2 rounded-[var(--radius-control)] px-2.5 py-2 text-left text-[14px] transition-colors',
                      selected
                        ? 'bg-action-tint font-medium text-action-strong'
                        : 'text-ink hover:bg-surface',
                    )}
                  >
                    <span className="flex flex-col">
                      <span className="tabular-nums-mono font-semibold">
                        {option.code} · {option.symbol}
                      </span>
                      <span className="text-[13px] font-normal text-muted">{option.label}</span>
                    </span>
                    {selected ? (
                      <Check className="h-4 w-4 shrink-0 text-action-strong" strokeWidth={1.5} aria-hidden="true" />
                    ) : null}
                  </button>
                );
              })}
            </div>,
            document.body,
          )
        : null}
    </>
  );
}
