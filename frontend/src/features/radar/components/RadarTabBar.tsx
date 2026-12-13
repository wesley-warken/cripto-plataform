import { Bell } from 'lucide-react';
import { useCallback, useEffect, useLayoutEffect, useRef } from 'react';
import { useNavigate } from 'react-router';
import { cn } from '@/shared/utils/cn';
import {
  RADAR_UNIFIED_TABS,
  type RadarViewId,
  type UnifiedIndicadoresTabId,
} from '../api/radarTypes';

export interface RadarTabBarProps {
  activeView: RadarViewId;
  onSelectView: (viewId: RadarViewId) => void;
}

export function RadarTabBar({ activeView, onSelectView }: RadarTabBarProps) {
  const navigate = useNavigate();
  const listRef = useRef<HTMLDivElement>(null);
  const pillRef = useRef<HTMLSpanElement>(null);
  const tabRefs = useRef<Record<string, HTMLButtonElement | null>>({});
  const initializedRef = useRef(false);

  const positionPill = useCallback((instant: boolean) => {
    const pill = pillRef.current;
    const activeButton = tabRefs.current[activeView];
    if (!pill || !activeButton) {
      return;
    }

    if (instant) {
      pill.style.transition = 'none';
    }

    pill.style.width = `${activeButton.offsetWidth}px`;
    pill.style.transform = `translateX(${activeButton.offsetLeft}px)`;

    if (instant) {
      // Force reflow so subsequent clicks animate cleanly without mount flash from x=0
      void pill.offsetWidth;
      pill.style.transition = '';
    }
  }, [activeView]);

  useLayoutEffect(() => {
    const instant = !initializedRef.current;
    positionPill(instant);
    initializedRef.current = true;
  }, [positionPill]);

  useEffect(() => {
    const list = listRef.current;
    if (!list || typeof ResizeObserver === 'undefined') {
      return;
    }
    const observer = new ResizeObserver(() => {
      positionPill(true);
    });
    observer.observe(list);
    return () => observer.disconnect();
  }, [positionPill]);

  function handleTabClick(tabId: UnifiedIndicadoresTabId) {
    if (tabId === 'monitor') {
      void navigate('/monitor');
      return;
    }
    onSelectView(tabId);
  }

  function handleKeyDown(event: React.KeyboardEvent<HTMLDivElement>) {
    const tabs = RADAR_UNIFIED_TABS;
    const currentIndex = tabs.findIndex((t) => t.id === activeView);
    if (currentIndex === -1) {
      return;
    }

    let nextIndex = currentIndex;
    if (event.key === 'ArrowRight') {
      nextIndex = (currentIndex + 1) % tabs.length;
    } else if (event.key === 'ArrowLeft') {
      nextIndex = (currentIndex - 1 + tabs.length) % tabs.length;
    } else if (event.key === 'Home') {
      nextIndex = 0;
    } else if (event.key === 'End') {
      nextIndex = tabs.length - 1;
    } else {
      return;
    }

    event.preventDefault();
    const targetTab = tabs[nextIndex];
    const targetButton = tabRefs.current[targetTab.id];
    targetButton?.focus();
    if (targetTab.id !== 'monitor') {
      onSelectView(targetTab.id);
    }
  }

  return (
    <div className="w-full overflow-x-auto pb-1">
      <div
        ref={listRef}
        role="tablist"
        aria-label="Sub-abas de indicadores técnicos do Radar"
        onKeyDown={handleKeyDown}
        className="t-tabs min-w-max !rounded-[var(--radius-panel)] border border-line bg-surface p-1"
      >
        <span
          ref={pillRef}
          aria-hidden="true"
          className="t-tabs-pill !top-1 !h-[calc(100%-8px)] !rounded-[var(--radius-control)] border-b-2 border-action bg-action-tint"
        />
        {RADAR_UNIFIED_TABS.map((tab) => {
          const isSelected = tab.id === activeView;
          const isMonitor = tab.id === 'monitor';
          return (
            <button
              key={tab.id}
              ref={(node) => {
                tabRefs.current[tab.id] = node;
              }}
              type="button"
              role="tab"
              id={`radar-tab-${tab.id}`}
              aria-selected={isSelected}
              aria-controls="radar-tabpanel"
              tabIndex={isSelected ? 0 : -1}
              onClick={() => handleTabClick(tab.id)}
              className={cn(
                't-tab inline-flex min-h-[38px] items-center gap-1.5 !rounded-[var(--radius-control)] px-3 py-2 text-[13px] font-medium whitespace-nowrap md:min-h-[36px]',
                isSelected ? 'font-semibold text-action-strong' : 'text-muted hover:text-ink',
              )}
            >
              {isMonitor ? (
                <Bell className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
              ) : null}
              <span>{tab.label}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
