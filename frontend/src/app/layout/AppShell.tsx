import { useQuery } from '@tanstack/react-query';
import { Info } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Outlet, useLocation } from 'react-router';
import { GlobalNonAdvisoryFooter } from '@/app/layout/GlobalNonAdvisoryFooter';
import { MobileNavDrawer } from '@/app/layout/MobileNavDrawer';
import {
  DEFAULT_PLATFORM_NAVIGATION,
  resolveActiveModuleFromPath,
} from '@/app/layout/navigationModel';
import { TopNavBar } from '@/app/layout/TopNavBar';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { platformApi } from '@/shared/api/client';

export function AppShell() {
  const location = useLocation();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const { setLastActiveModule, storageNoticePtBr } = useCurrency();

  const { data: navigation = DEFAULT_PLATFORM_NAVIGATION } = useQuery({
    queryKey: ['platform', 'navigation'],
    queryFn: ({ signal }) => platformApi.getNavigation({ signal }),
    initialData: DEFAULT_PLATFORM_NAVIGATION,
    staleTime: 5 * 60_000,
    retry: false,
  });

  useEffect(() => {
    const activeModule = resolveActiveModuleFromPath(location.pathname);
    setLastActiveModule(activeModule);
    setMobileMenuOpen(false);
  }, [location.pathname, setLastActiveModule]);

  return (
    <div className="flex min-h-dvh flex-col bg-canvas text-ink">
      <TopNavBar
        items={navigation.items}
        mobileMenuOpen={mobileMenuOpen}
        onToggleMobileMenu={() => setMobileMenuOpen((prev) => !prev)}
      />

      <MobileNavDrawer
        open={mobileMenuOpen}
        onClose={() => setMobileMenuOpen(false)}
        items={navigation.items}
      />

      {storageNoticePtBr ? (
        <div className="border-b border-line bg-surface">
          <div className="wrap flex items-center gap-2 py-2 text-[13px] text-muted" role="status">
            <Info className="h-4 w-4 shrink-0 text-info" strokeWidth={1.5} aria-hidden="true" />
            <span>{storageNoticePtBr}</span>
          </div>
        </div>
      ) : null}

      <main id="main-content" tabIndex={-1} className="wrap flex-1 py-6 outline-none">
        <Outlet />
      </main>

      <GlobalNonAdvisoryFooter notice={navigation.universalNonAdvisoryNotice} />
    </div>
  );
}
