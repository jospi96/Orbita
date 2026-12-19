import { ChangeDetectionStrategy, Component, input } from '@angular/core';

export type AlertTone = 'error' | 'info' | 'success';

/** Messaggio in evidenza. Gli errori usano role="alert" e vengono letti subito dagli screen reader. */
@Component({
  selector: 'app-alert',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '[class]': "'alert alert--' + tone()",
    '[attr.role]': "tone() === 'error' ? 'alert' : 'status'",
  },
  template: `<ng-content />`,
  styles: `
    :host {
      display: block;
      padding: 0.75rem 1rem;
      border-radius: 0.5rem;
      border: 1px solid currentColor;
    }
    :host(.alert--error) {
      color: #9f1239;
      background: #fff1f2;
    }
    :host(.alert--info) {
      color: #1e3a8a;
      background: #eff6ff;
    }
    :host(.alert--success) {
      color: #14532d;
      background: #f0fdf4;
    }
  `,
})
export class Alert {
  readonly tone = input<AlertTone>('error');
}
