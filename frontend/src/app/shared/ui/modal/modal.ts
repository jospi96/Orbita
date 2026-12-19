import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterRenderEffect,
  input,
  output,
  viewChild,
} from '@angular/core';

/** Finestra modale sopra <dialog>: si chiude con Esc o con il pulsante Chiudi. */
@Component({
  selector: 'app-modal',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <dialog #dialog [attr.aria-label]="label()" (close)="closed.emit()">
      <div class="modal-head">
        <h2>{{ label() }}</h2>
        <button type="button" class="btn btn--ghost btn--small" (click)="dialog.close()">
          Chiudi
        </button>
      </div>
      <ng-content />
    </dialog>
  `,
  styles: `
    dialog {
      width: min(40rem, calc(100vw - 2rem));
    }
    .modal-head {
      display: flex;
      justify-content: space-between;
      align-items: start;
      gap: 1rem;
    }
  `,
})
export class Modal {
  readonly label = input.required<string>();
  readonly closed = output<void>();

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    afterRenderEffect(() => {
      const el = this.dialog().nativeElement;
      if (!el.open) {
        // jsdom non implementa showModal: nei test basta l'attributo open.
        if (typeof el.showModal === 'function') {
          el.showModal();
        } else {
          el.setAttribute('open', '');
        }
      }
    });
  }
}
