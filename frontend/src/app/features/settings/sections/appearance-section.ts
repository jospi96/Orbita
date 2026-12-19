import {
  ChangeDetectionStrategy,
  Component,
  OnDestroy,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Observable, Subscription, catchError, finalize, of } from 'rxjs';
import { MediaResponse, ThemeRequest, ThemeResponse } from '@core/api/generated/models';
import { ImpostazioniAspettoService, PiattaformaTenantService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { themeVariables } from '@core/theme/theme-css';
import { FONT_CHOICES, ThemeTokens } from '@core/theme/theme.model';
import { ThemeService } from '@core/theme/theme.service';
import { Alert } from '@shared/ui/alert/alert';

type ImageKind = MediaResponse['kind'];
/** Valori in modifica: i token del tema piu' le immagini (null = nessuna). */
type ThemeForm = ThemeTokens & Pick<ThemeResponse, 'logoId' | 'faviconId' | 'coverId'>;
type ColorKey =
  'primaryColor' | 'secondaryColor' | 'backgroundColor' | 'surfaceColor' | 'textColor';

interface ImageSlot {
  kind: ImageKind;
  label: string;
  idKey: 'logoId' | 'faviconId' | 'coverId';
  accept: string;
}

/** Editor del tema con anteprima dal vivo, per la piattaforma o per un salone. */
@Component({
  selector: 'app-appearance-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './appearance-section.html',
  styleUrl: './appearance-section.scss',
})
export class AppearanceSection implements OnDestroy {
  private readonly api = inject(ImpostazioniAspettoService);
  private readonly themes = inject(ThemeService);

  protected readonly fonts = FONT_CHOICES;
  protected readonly colors: readonly { key: ColorKey; label: string }[] = [
    { key: 'primaryColor', label: 'Primario' },
    { key: 'secondaryColor', label: 'Secondario' },
    { key: 'backgroundColor', label: 'Sfondo' },
    { key: 'surfaceColor', label: 'Schede' },
    { key: 'textColor', label: 'Testo' },
  ];
  protected readonly images: readonly ImageSlot[] = [
    { kind: 'LOGO', label: 'Logo', idKey: 'logoId', accept: 'image/png,image/jpeg,image/webp' },
    {
      kind: 'FAVICON',
      label: 'Favicon',
      idKey: 'faviconId',
      accept: 'image/png,image/x-icon,image/vnd.microsoft.icon',
    },
    {
      kind: 'COVER',
      label: 'Copertina',
      idKey: 'coverId',
      accept: 'image/png,image/jpeg,image/webp',
    },
  ];

  protected readonly tenants = toSignal(
    inject(PiattaformaTenantService)
      .platformTenantList()
      .pipe(catchError(() => of([]))),
    { initialValue: [] },
  );
  protected readonly templates = toSignal(
    this.api.adminAppearanceTemplates().pipe(catchError(() => of([]))),
    { initialValue: [] },
  );

  /** Salone in modifica; null = tema della piattaforma. */
  protected readonly target = signal<string | null>(null);
  protected readonly loaded = signal<ThemeResponse | null>(null);
  protected readonly form = signal<ThemeForm | null>(null);
  /** Anteprime delle immagini appena caricate o di quelle gia' salvate. */
  protected readonly imageUrls = signal<Partial<Record<ImageKind, string | null>>>({});
  protected readonly livePreview = signal(false);
  protected readonly saving = signal(false);
  /** Richieste del salone in modifica: cambiando salone si annullano, cosi' non arrivano in ritardo. */
  private inflight = new Subscription();
  protected readonly message = signal<{ tone: 'error' | 'success'; text: string } | null>(null);

  protected readonly previewStyle = computed(() => {
    const form = this.form();
    return form ? themeVariables(form) : {};
  });

  constructor() {
    effect(() => this.load(this.target()));
    effect(() => {
      const form = this.form();
      this.themes.preview(this.livePreview() && form ? form : null);
    });
  }

  ngOnDestroy(): void {
    this.inflight.unsubscribe();
    this.themes.preview(null);
  }

  protected chooseTarget(value: string): void {
    this.target.set(value || null);
  }

  protected patch<K extends keyof ThemeForm>(key: K, value: ThemeForm[K]): void {
    const form = this.form();
    if (form) {
      this.form.set({ ...form, [key]: value });
    }
  }

  protected setColor(key: ColorKey, value: string): void {
    if (/^#[0-9a-fA-F]{6}$/.test(value)) {
      this.patch(key, value.toUpperCase());
    }
  }

  protected upload(slot: ImageSlot, event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (!file) {
      return;
    }
    this.message.set(null);
    this.inflight.add(
      this.api
        .adminAppearanceUpload({ kind: slot.kind, tenantId: this.target(), body: { file } })
        .subscribe({
          next: (media) => {
            this.patch(slot.idKey, media.id);
            this.imageUrls.update((urls) => ({ ...urls, [slot.kind]: media.url }));
          },
          error: (e: unknown) => this.message.set({ tone: 'error', text: problemMessage(e) }),
        }),
    );
  }

  protected removeImage(slot: ImageSlot): void {
    this.patch(slot.idKey, null);
    this.imageUrls.update((urls) => ({ ...urls, [slot.kind]: null }));
  }

  protected save(): void {
    const form = this.form();
    if (!form || this.saving()) {
      return;
    }
    const tenantId = this.target();
    const body: ThemeRequest = {
      ...form,
      logoId: form.logoId ?? undefined,
      faviconId: form.faviconId ?? undefined,
      coverId: form.coverId ?? undefined,
    };
    const request: Observable<ThemeResponse> = tenantId
      ? this.api.adminAppearanceUpdateTenant({ tenantId, body })
      : this.api.adminAppearanceUpdatePlatform({ body });
    this.run(request, 'Tema salvato.');
  }

  protected reset(): void {
    const tenantId = this.target();
    if (tenantId) {
      this.run(
        this.api.adminAppearanceResetTenant({ tenantId }),
        'Il salone usa di nuovo il tema della piattaforma.',
      );
    }
  }

  private run(request: Observable<ThemeResponse>, success: string): void {
    this.saving.set(true);
    this.message.set(null);
    this.inflight.add(
      request.pipe(finalize(() => this.saving.set(false))).subscribe({
        next: (theme) => {
          this.fill(theme);
          this.themes.reload();
          this.message.set({ tone: 'success', text: success });
        },
        error: (e: unknown) => this.message.set({ tone: 'error', text: problemMessage(e) }),
      }),
    );
  }

  private load(tenantId: string | null): void {
    this.inflight.unsubscribe();
    this.inflight = new Subscription();
    this.form.set(null);
    this.message.set(null);
    const request = tenantId
      ? this.api.adminAppearanceTenant({ tenantId })
      : this.api.adminAppearancePlatform();
    this.inflight.add(
      request.subscribe({
        next: (theme) => this.fill(theme),
        error: (e: unknown) => this.message.set({ tone: 'error', text: problemMessage(e) }),
      }),
    );
  }

  private fill(theme: ThemeResponse): void {
    this.loaded.set(theme);
    this.form.set({
      template: theme.template,
      primaryColor: theme.primaryColor,
      secondaryColor: theme.secondaryColor,
      backgroundColor: theme.backgroundColor,
      surfaceColor: theme.surfaceColor,
      textColor: theme.textColor,
      fontFamily: theme.fontFamily,
      radiusPx: theme.radiusPx,
      logoId: theme.logoId,
      faviconId: theme.faviconId,
      coverId: theme.coverId,
    });
    this.imageUrls.set({ LOGO: theme.logoUrl, FAVICON: theme.faviconUrl, COVER: theme.coverUrl });
  }
}
