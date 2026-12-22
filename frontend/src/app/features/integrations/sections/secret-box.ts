import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';

/** Un segreto che si vede una volta sola, da copiare prima di chiudere. */
@Component({
  selector: 'app-secret-box',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="secret" role="status">
      <strong>{{ label() }}</strong>
      <code>{{ value() }}</code>
      <span>Copialo adesso e conservalo al sicuro: non sarà più visibile.</span>
      <div class="actions">
        <button class="btn btn--primary btn--small" type="button" (click)="copy()">
          {{ copied() ? 'Copiato' : 'Copia' }}
        </button>
        <button class="btn btn--ghost btn--small" type="button" (click)="closed.emit()">
          Ho finito
        </button>
      </div>
    </div>
  `,
  styles: `
    .secret {
      display: grid;
      gap: 0.6rem;
      padding: 1rem;
      border: 1px solid var(--color-primary);
      border-radius: var(--radius);
    }
    code {
      overflow-wrap: anywhere;
      user-select: all;
    }
  `,
})
export class SecretBox {
  readonly label = input.required<string>();
  readonly value = input.required<string>();
  readonly closed = output();

  protected readonly copied = signal(false);

  /** Senza permesso per gli appunti il testo si può comunque selezionare. */
  protected copy(): void {
    navigator.clipboard?.writeText(this.value()).then(
      () => this.copied.set(true),
      () => this.copied.set(false),
    );
  }
}
