import { Bell, ChevronDown, Clock, Newspaper, TrendingUp } from 'lucide-react';
import { useEffect, useId, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { Link, useLocation } from 'react-router';
import type { NavigationItem } from '@/shared/api/types';
import { cn } from '@/shared/utils/cn';

export interface MonitorDropdownProps {
  item: NavigationItem;
}

function getSubmenuIcon(moduleKey: string) {
  switch (moduleKey) {
    case 'MONITOR_ALERTS':
      return Bell;
    case 'NEWS':
      return Newspaper;
    case 'MONEY_FLOW':
      return TrendingUp;
    default:
      return Clock;
  }
}

export function MonitorDropdown({ item }: MonitorDropdownProps) {
  const location = useLocation();
  const [open, setOpen] = useState(false);
  const [coords, setCoords] = useState<{ top: number; left: number }>({ top: 60, left: 16 });
  const triggerRef = useRef<HTMLButtonElement>(null);
  const menuRef = useRef<HTMLDivElement>(null);
  const menuId = useId();

  const isActive =
    location.pathname === '/monitor' ||
    location.pathname.startsWith('/monitor/') ||
    location.pathname.startsWith('/news');

  useEffect(() => {
    setOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    if (!open) {
      return;
    }

    const updatePosition = () => {
      const rect = triggerRef.current?.getBoundingClientRect();
      if (!rect) return;
      const estimatedWidth = 264;
      const clampedLeft = Math.min(rect.left, Math.max(12, window.innerWidth - estimatedWidth - 12));
      setCoords({
        top: rect.bottom + 6,
        left: clampedLeft,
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

  return (
    <>
      <button
        ref={triggerRef}
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        aria-haspopup="menu"
        aria-expanded={open}
        aria-controls={open ? menuId : undefined}
        className={cn(
          'relative inline-flex h-[56px] items-center gap-1.5 px-3 text-[14px] font-medium transition-colors',
          isActive
            ? 'bg-action-tint text-action-strong after:absolute after:inset-x-0 after:bottom-0 after:h-[2px] after:bg-action'
            : 'text-muted hover:bg-elevated hover:text-ink',
        )}
      >
        <span>{item.labelPtBr}</span>
        <ChevronDown
          className={cn('h-4 w-4 transition-transform', open && 'rotate-180')}
          strokeWidth={1.5}
          aria-hidden="true"
        />
      </button>

      {open && typeof document !== 'undefined'
        ? createPortal(
            <div
              ref={menuRef}
              id={menuId}
              role="menu"
              aria-label="Submenus de Monitor"
              data-open="true"
              style={{
                position: 'fixed',
                top: `${coords.top}px`,
                left: `${coords.left}px`,
              }}
              className="t-dropdown z-50 w-66 rounded-[var(--radius-overlay)] border border-line-strong bg-elevated p-1.5 shadow-lg"
            >
              {item.children.map((child) => {
                const Icon = getSubmenuIcon(child.moduleKey);
                const childActive =
                  child.routePath === '/monitor'
                    ? location.pathname === '/monitor'
                    : location.pathname.startsWith(child.routePath);
                const isFuture = child.availabilityStatus === 'FUTURE_EXTENSION';

                return (
                  <Link
                    key={child.moduleKey}
                    to={child.routePath}
                    role="menuitem"
                    aria-current={childActive ? 'page' : undefined}
                    onClick={() => setOpen(false)}
                    className={cn(
                      'flex min-h-[44px] items-center justify-between gap-2 rounded-[var(--radius-control)] px-3 py-2 text-[14px] font-medium transition-colors',
                      childActive
                        ? 'bg-action-tint text-action-strong'
                        : 'text-ink hover:bg-surface',
                    )}
                  >
                    <span className="inline-flex items-center gap-2.5">
                      <Icon
                        className={cn('h-4 w-4 shrink-0', childActive ? 'text-action-strong' : 'text-muted')}
                        strokeWidth={1.5}
                        aria-hidden="true"
                      />
                      <span>{child.labelPtBr}</span>
                    </span>
                    {isFuture ? (
                      <span className="rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-2 py-0.5 text-[13px] font-medium text-info-text">
                        Em breve
                      </span>
                    ) : null}
                  </Link>
                );
              })}
            </div>,
            document.body,
          )
        : null}
    </>
  );
}
