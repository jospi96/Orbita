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
      border: 1px solid currentColor;
    }
    :host {
      border-radius: var(--radius);
    }
    :host(.alert--error) {
      color: var(--color-danger);
      background: color-mix(in srgb, var(--color-danger) 8%, var(--color-surface));
    }
    :host(.alert--info) {
      color: var(--color-primary);
      background: color-mix(in srgb, var(--color-primary) 8%, var(--color-surface));
    }
    :host(.alert--success) {
      color: var(--color-success);
      background: color-mix(in srgb, var(--color-success) 8%, var(--color-surface));
    }
  `,
})
export class Alert {
  readonly tone = input<AlertTone>('error');
}
