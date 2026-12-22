import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TaxRulesResponse } from '@core/api/generated/models';
import { CedoliniRegoleService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate } from '@shared/util/format';
import { Observable } from 'rxjs';
import { BracketsEditor } from './brackets-editor';
import { RuleFields, ruleValues } from './rule-fields';

/** Scaglioni, detrazioni, bonus e soglie, con la data da cui valgono. */
@Component({
  selector: 'app-tax-rules-section',
  imports: [FormsModule, Alert, BracketsEditor, RuleFields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="row">
        @for (r of all(); track r.validFrom) {
          <button
            class="btn"
            type="button"
            [class.btn--primary]="editing()?.id === r.id && !copying()"
            (click)="edit(r)"
          >
            Dal {{ date(r.validFrom) }}
          </button>
        }
        <button class="btn" type="button" [class.btn--primary]="copying()" (click)="copy()">
          Nuova decorrenza
        </button>
      </div>
      @if (editing(); as r) {
        <form class="card stack" #f="ngForm" (ngSubmit)="save(r)">
          <p class="muted">
            Valori di partenza per il 2026, raccolti da fonti pubbliche a dicembre 2026. Quando
            cambia la legge crea una nuova decorrenza: i mesi precedenti restano com’erano.
          </p>
          <label class="field from">
            Valgono dal
            <input name="validFrom" type="date" required [(ngModel)]="r.validFrom" />
          </label>
          <app-brackets-editor
            label="Scaglioni IRPEF"
            name="tax"
            [brackets]="r.taxBrackets"
            (bracketsChange)="editing.set({ ...r, taxBrackets: $event })"
          />
          <app-brackets-editor
            label="Somma esente per i redditi bassi (taglio del cuneo)"
            name="exempt"
            [openEnded]="false"
            [brackets]="r.exemptBrackets"
            (bracketsChange)="editing.set({ ...r, exemptBrackets: $event })"
          />
          <app-rule-fields [amounts]="r.amounts" />
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
              Salva
            </button>
            @if (r.id && !copying() && all().length > 1) {
              <button
                class="btn btn--danger"
                type="button"
                [disabled]="busy()"
                (click)="remove(r.id)"
              >
                Elimina
              </button>
            }
          </div>
        </form>
      }
    </div>
  `,
  styles: `
    p {
      margin: 0;
    }
    .from {
      max-width: 14rem;
    }
  `,
})
export class TaxRulesSection {
  private readonly api = inject(CedoliniRegoleService);

  protected readonly date = formatDate;
  protected readonly all = signal<TaxRulesResponse[]>([]);
  protected readonly editing = signal<TaxRulesResponse | null>(null);
  protected readonly copying = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected edit(rules: TaxRulesResponse): void {
    this.notice.set(null);
    this.copying.set(false);
    this.editing.set(structuredClone(rules));
  }

  /** Si parte dai valori più recenti, dal gennaio successivo. */
  protected copy(): void {
    const latest = this.all()[0];
    this.notice.set(null);
    this.copying.set(true);
    const year = Number(latest.validFrom.slice(0, 4)) + 1;
    this.editing.set({ ...structuredClone(latest), id: null, validFrom: `${year}-01-01` });
  }

  protected save(rules: TaxRulesResponse): void {
    const body = {
      validFrom: rules.validFrom,
      amounts: ruleValues(rules.amounts),
      taxBrackets: rules.taxBrackets,
      exemptBrackets: rules.exemptBrackets,
    };
    this.run(
      rules.id
        ? this.api.payrollSetupUpdateTaxRules({ id: rules.id, body })
        : this.api.payrollSetupCreateTaxRules({ body }),
      'Regole salvate.',
    );
  }

  protected remove(id: string): void {
    if (confirm('Eliminare questa decorrenza? Varranno le regole precedenti.')) {
      this.run(this.api.payrollSetupDeleteTaxRules({ id }), 'Decorrenza eliminata.');
    }
  }

  private run(request: Observable<unknown>, message: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.load(message);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(message: string | null = null): void {
    this.api.payrollSetupTaxRules().subscribe({
      next: (all) => {
        this.all.set(all);
        this.edit(all[0]);
        this.notice.set(message);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
