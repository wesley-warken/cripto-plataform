import { lazy } from 'react';

export { default as CountUp } from './CountUp';
export { default as Counter } from './Counter';
export { default as SpotlightCard } from './SpotlightCard';
export { default as GlareHover } from './GlareHover';
export { default as ClickSpark } from './ClickSpark';
export { default as DecryptedText } from './DecryptedText';
export { default as BlurText } from './BlurText';
export { default as StatusMark, type StatusMarkProps, type StatusMarkStatus } from './StatusMark';
export {
  default as AnimatedList,
  type AnimatedListEntry,
  type AnimatedListItem,
} from './AnimatedList';

/**
 * Lazy-loaded architectural backdrops — strictly restricted by DESIGN.md to:
 * - LazyDotGrid: Landing Hero (Persuade) and Deep Chart empty state only.
 * - LazyBeams: Landing Hero (Persuade) only. Never behind tables, charts, or forms.
 */
export const LazyDotGrid = lazy(() => import('./DotGrid'));
export const LazyBeams = lazy(() => import('./Beams'));
