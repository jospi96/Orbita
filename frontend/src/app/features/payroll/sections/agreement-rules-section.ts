import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AgreementRulesResponse } from '@core/api/generated/models';
import { CedoliniRegoleService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { RuleFields, ruleValues } from './rule-fields';

/** Percentuali e regole del cedolino per ogni contratto nazionale usato dall'azienda. */
@Component({
  selector: 'app-agreement-rules-section',
  imports: [FormsModule, Alert, RuleFields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (saved(); as name) {
        <app-alert tone="success">Regole di {{ name }} salvate.</app-alert>
      }
      <p class="muted">
        Dipendono dal contratto, dal settore e dal numero di dipendenti: chiedile a chi fa le paghe.
      </p>
      @for (r of rules(); track r.agreementId) {
        <form class="card stack" #f="ngForm" (ngSubmit)="save(r)">
          <h2>{{ r.agreementName }}</h2>
          <app-rule-fields [amounts]="r.amounts" />
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
              Salva
            </button>
          </div>
        </form>
      } @empty {
        @if (loaded()) {
          <p class="muted">
            Nessun contratto nazionale: aggiungilo prima in Gestione personale, Contratti nazionali.
          </p>
        }
      }
    </div>
  `,
  styles: `
    p,
    h2 {
      margin: 0;
    }
  `,
})
export class AgreementRulesSection {
  private readonly api = inject(CedoliniRegoleService);

  protected readonly rules = signal<AgreementRulesResponse[]>([]);
  protected readonly loaded = signal(false);
  protected readonly busy = signal(false);
  protected readonly saved = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api.payrollSetupAgreementRules().subscribe({
      next: (rules) => {
        this.rules.set(rules);
        this.loaded.set(true);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(rules: AgreementRulesResponse): void {
    this.busy.set(true);
    this.error.set(null);
    this.saved.set(null);
    const body = { amounts: ruleValues(rules.amounts) };
    this.api.payrollSetupUpdateAgreementRules({ agreementId: rules.agreementId, body }).subscribe({
      next: () => {
        this.busy.set(false);
        this.saved.set(rules.agreementName);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
