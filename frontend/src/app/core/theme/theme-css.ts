import { ThemeTokens } from './theme.model';

/**
 * Variabili CSS del tema. I componenti usano solo queste: cambiare tema o template non tocca le
 * pagine. Il colore del testo sui pulsanti si calcola dal contrasto con il colore primario.
 */
export function themeVariables(theme: ThemeTokens): Record<string, string> {
  return {
    '--color-primary': theme.primaryColor,
    '--color-on-primary': readableOn(theme.primaryColor),
    '--color-secondary': theme.secondaryColor,
    '--color-on-secondary': readableOn(theme.secondaryColor),
    '--color-bg': theme.backgroundColor,
    '--color-surface': theme.surfaceColor,
    '--color-text': theme.textColor,
    '--font-family': fontStack(theme.fontFamily),
    '--radius': `${theme.radiusPx}px`,
  };
}

/** Pila di font CSS: la famiglia scelta e i font di sistema come riserva. */
export function fontStack(family: string): string {
  return family === 'system-ui'
    ? "system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif"
    : `'${family}', system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif`;
}

/** Nero o bianco, quello che si legge meglio sul colore dato (luminanza relativa WCAG). */
export function readableOn(hex: string): string {
  const [r, g, b] = [1, 3, 5].map((i) => {
    const channel = parseInt(hex.slice(i, i + 2), 16) / 255;
    return channel <= 0.03928 ? channel / 12.92 : ((channel + 0.055) / 1.055) ** 2.4;
  });
  const luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b;
  return luminance > 0.4 ? '#111827' : '#FFFFFF';
}
