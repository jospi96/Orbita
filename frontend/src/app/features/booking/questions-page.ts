import { ChangeDetectionStrategy, Component, inject, input } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { problemMessage } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import { QuestionsChat } from '@shared/components/questions-chat/questions-chat';
import { useSalonOfLink } from './customer-account.state';

/** Conversazione aperta dal link nelle email: vale per le domande fatte dal salone e dal negozio. */
@Component({
  selector: 'app-questions-page',
  imports: [QuestionsChat],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--narrow">
      <app-questions-chat [link]="token()" [problem]="problem" />
    </section>
  `,
})
export class QuestionsPage {
  /** Dall'indirizzo: il segreto ricevuto via email. */
  readonly token = input.required<string>();
  protected readonly problem = problemMessage;

  constructor() {
    useSalonOfLink(inject(ActivatedRoute), inject(TenantStore));
  }
}
