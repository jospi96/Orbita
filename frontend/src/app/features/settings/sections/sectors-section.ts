import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { catchError, of } from 'rxjs';
import { SectorProfileResponse, UpdateSectorProfileRequest } from '@core/api/generated/models';
import {
  ImpostazioniAspettoService,
  ImpostazioniSettoriService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { MODULES, ModuleCode } from './labels';

interface Draft extends UpdateSectorProfileRequest {
  sector: SectorProfileResponse['sector'];
}

/** Template di settore: moduli e aspetto proposti ai nuovi saloni di ogni settore. */
@Component({
  selector: 'app-sectors-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <p class="muted">
        Valori proposti quando si crea un salone di quel settore. I saloni esistenti non cambiano.
      </p>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="grid-2">
        @for (d of drafts(); track d.sector) {
          <form class="card stack" (ngSubmit)="save(d)">
            <label class="field">
              Nome
              <input
                [name]="d.sector + '-name'"
                required
                maxlength="80"
                [(ngModel)]="d.displayName"
              />
            </label>
            <label class="field">
              Descrizione
              <textarea
                [name]="d.sector + '-description'"
                rows="2"
                maxlength="500"
                [(ngModel)]="d.description"
              ></textarea>
            </label>
            <fieldset class="stack">
              <legend>Moduli predefiniti</legend>
              <div class="row">
                @for (m of modules; track m.code) {
                  <label class="check">
                    <input
                      type="checkbox"
                      [checked]="d.defaultModules.includes(m.code)"
                      (change)="toggle(d, m.code)"
                    />
                    {{ m.label }}
                  </label>
                }
              </div>
            </fieldset>
            <label class="field">
              Template grafico
              <select [name]="d.sector + '-template'" [(ngModel)]="d.defaultUiTemplate">
                @for (t of templates(); track t.code) {
                  <option [value]="t.code">{{ t.displayName }}</option>
                }
              </select>
            </label>
            <div class="row">
              <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
            </div>
          </form>
        }
      </div>
    </div>
  `,
})
export class SectorsSection {
  private readonly api = inject(ImpostazioniSettoriService);

  protected readonly modules = MODULES;
  protected readonly templates = toSignal(
    inject(ImpostazioniAspettoService)
      .adminAppearanceTemplates()
      .pipe(catchError(() => of([]))),
    { initialValue: [] },
  );
  protected readonly drafts = signal<Draft[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.api.sectorProfileList().subscribe({
      next: (list) => this.drafts.set(list.map(toDraft)),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected toggle(draft: Draft, code: ModuleCode): void {
    draft.defaultModules = draft.defaultModules.includes(code)
      ? draft.defaultModules.filter((m) => m !== code)
      : [...draft.defaultModules, code];
  }

  protected save(draft: Draft): void {
    const { sector, ...body } = draft;
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    this.api
      .sectorProfileUpdate({
        sector,
        body: { ...body, description: body.description || undefined },
      })
      .subscribe({
        next: (saved) => {
          this.busy.set(false);
          this.drafts.update((list) =>
            list.map((d) => (d.sector === saved.sector ? toDraft(saved) : d)),
          );
          this.notice.set(`Template "${saved.displayName}" salvato.`);
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }
}

function toDraft(profile: SectorProfileResponse): Draft {
  return {
    sector: profile.sector,
    displayName: profile.displayName,
    description: profile.description ?? '',
    defaultModules: [...profile.defaultModules],
    defaultUiTemplate: profile.defaultUiTemplate,
  };
}
