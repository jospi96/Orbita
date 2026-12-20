import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CatalogoLingueService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Lingue proposte; altre si aggiungono con il codice ISO di due lettere. */
const COMMON_LANGUAGES: Record<string, string> = {
  it: 'Italiano',
  en: 'Inglese',
  fr: 'Francese',
  de: 'Tedesco',
  es: 'Spagnolo',
  pt: 'Portoghese',
  nl: 'Olandese',
};

/** Lingue del catalogo: titoli e descrizioni si scrivono in ognuna delle lingue attive. */
@Component({
  selector: 'app-languages-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="card stack" (ngSubmit)="save()">
      <h2>Lingue del catalogo</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (saved()) {
        <app-alert tone="success">Lingue salvate.</app-alert>
      }
      <div class="row">
        @for (code of available(); track code) {
          <label class="check">
            <input
              type="checkbox"
              [checked]="languages().includes(code)"
              [disabled]="code === defaultLanguage"
              (change)="toggle(code)"
            />
            {{ label(code) }}
          </label>
        }
      </div>
      <div class="row">
        <label class="field">
          Lingua predefinita
          <select name="default" [(ngModel)]="defaultLanguage">
            @for (code of languages(); track code) {
              <option [value]="code">{{ label(code) }}</option>
            }
          </select>
        </label>
        <label class="field">
          Altra lingua (codice ISO)
          <input name="extra" maxlength="2" pattern="[a-z]{2}" [(ngModel)]="extra" />
        </label>
        <button
          class="btn btn--ghost"
          type="button"
          [disabled]="!validExtra()"
          (click)="addExtra()"
        >
          Aggiungi lingua
        </button>
      </div>
      <div>
        <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
      </div>
    </form>
  `,
})
export class LanguagesSection {
  private readonly api = inject(CatalogoLingueService);

  protected readonly languages = signal<string[]>(['it']);
  protected readonly available = signal<string[]>(Object.keys(COMMON_LANGUAGES));
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);
  protected defaultLanguage = 'it';
  protected extra = '';

  constructor() {
    this.api.catalogSettingsGet().subscribe({
      next: (s) => this.apply(s.defaultLanguage, s.languages),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected label(code: string): string {
    return COMMON_LANGUAGES[code] ?? code.toUpperCase();
  }

  protected toggle(code: string): void {
    this.saved.set(false);
    this.languages.update((list) =>
      list.includes(code) ? list.filter((l) => l !== code) : [...list, code],
    );
  }

  protected validExtra(): boolean {
    return /^[a-z]{2}$/.test(this.extra);
  }

  protected addExtra(): void {
    const code = this.extra;
    this.extra = '';
    this.available.update((list) => (list.includes(code) ? list : [...list, code]));
    if (!this.languages().includes(code)) {
      this.toggle(code);
    }
  }

  protected save(): void {
    this.busy.set(true);
    this.error.set(null);
    const body = { defaultLanguage: this.defaultLanguage, languages: this.languages() };
    this.api.catalogSettingsUpdate({ body }).subscribe({
      next: (s) => {
        this.busy.set(false);
        this.saved.set(true);
        this.apply(s.defaultLanguage, s.languages);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private apply(defaultLanguage: string, languages: string[]): void {
    this.defaultLanguage = defaultLanguage;
    this.languages.set(languages);
    this.available.update((list) => [...new Set([...list, ...languages])]);
  }
}
