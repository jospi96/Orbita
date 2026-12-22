import { DOCUMENT } from '@angular/common';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { ThemeResponse } from '@core/api/generated/models';
import { AspettoService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { TenantStore } from '@core/tenant/tenant.store';
import { themeVariables } from './theme-css';
import { FONT_CHOICES, ThemeTokens, UiTemplateCode } from './theme.model';

const DEFAULT_TEMPLATE: UiTemplateCode = 'PROFESSIONALE';

/**
 * Tema corrente: lo carica dal backend per il salone su cui si lavora e lo applica come variabili
 * CSS sulla radice del documento, insieme a favicon e font. L'editor delle impostazioni puo'
 * applicarne uno in prova con {@link preview}.
 */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly api = inject(AspettoService);
  private readonly document = inject(DOCUMENT);
  private readonly saved = signal<ThemeResponse | null>(null);
  private readonly previewing = signal<ThemeTokens | null>(null);
  private readonly loadedFonts = new Set<string>();

  /** Tema salvato del salone (o della piattaforma). */
  readonly theme = this.saved.asReadonly();
  readonly template = computed<UiTemplateCode>(
    () => this.previewing()?.template ?? this.saved()?.template ?? DEFAULT_TEMPLATE,
  );
  readonly logoUrl = computed(() => this.saved()?.logoUrl ?? null);
  readonly coverUrl = computed(() => this.saved()?.coverUrl ?? null);
  readonly brandName = computed(() => this.saved()?.tenantName ?? 'Orbita');
  /** False se il salone e' sospeso: le pagine pubbliche lo dicono invece di fallire. */
  readonly tenantActive = computed(() => this.saved()?.tenantActive ?? true);

  constructor() {
    const tenants = inject(TenantStore);
    const session = inject(AuthSession);
    // Ricarica quando cambia il salone o chi e' collegato (il super admin vede la piattaforma).
    effect(() => {
      tenants.tenantId();
      session.user();
      this.reload();
    });
    effect(() => this.apply(this.previewing() ?? this.saved()));
  }

  reload(): void {
    this.api.appearanceCurrent().subscribe({
      next: (theme) => this.saved.set(theme),
      error: () => undefined,
    });
  }

  /** Mostra un tema non ancora salvato su tutta l'applicazione. */
  preview(tokens: ThemeTokens | null): void {
    this.previewing.set(tokens);
  }

  private apply(theme: ThemeTokens | ThemeResponse | null): void {
    if (!theme) {
      return;
    }
    const root = this.document.documentElement;
    for (const [name, value] of Object.entries(themeVariables(theme))) {
      root.style.setProperty(name, value);
    }
    root.dataset['template'] = theme.template.toLowerCase();
    this.loadFont(theme.fontFamily);
    if ('faviconUrl' in theme) {
      this.setFavicon(theme.faviconUrl);
    }
  }

  private loadFont(family: string): void {
    const choice = FONT_CHOICES.find((f) => f.family === family);
    if (!choice?.webFont || this.loadedFonts.has(family)) {
      return;
    }
    this.loadedFonts.add(family);
    const link = this.document.createElement('link');
    link.rel = 'stylesheet';
    link.href = `https://fonts.googleapis.com/css2?family=${encodeURIComponent(family)}:wght@400;500;600;700&display=swap`;
    this.document.head.appendChild(link);
  }

  private setFavicon(url: string | null): void {
    let link = this.document.querySelector<HTMLLinkElement>('link[rel="icon"]');
    if (!link) {
      link = this.document.createElement('link');
      link.rel = 'icon';
      this.document.head.appendChild(link);
    }
    link.href = url ?? 'favicon.ico';
  }
}
