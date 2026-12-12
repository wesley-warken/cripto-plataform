import '@fontsource-variable/jetbrains-mono';
import '@fontsource-variable/plus-jakarta-sans';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { CurrencyProvider } from '@/app/providers/CurrencyContext';
import { PrivacyProvider } from '@/app/providers/PrivacyContext';
import { QueryProvider } from '@/app/providers/QueryProvider';
import { ThemeProvider } from '@/app/providers/ThemeProvider';
import { AppRouter } from '@/app/router';
import './index.css';

const rootElement = document.getElementById('root');
if (!rootElement) {
  throw new Error('Elemento #root não encontrado no documento.');
}

createRoot(rootElement).render(
  <StrictMode>
    <QueryProvider>
      <ThemeProvider>
        <PrivacyProvider>
          <CurrencyProvider>
            <AppRouter />
          </CurrencyProvider>
        </PrivacyProvider>
      </ThemeProvider>
    </QueryProvider>
  </StrictMode>,
);
