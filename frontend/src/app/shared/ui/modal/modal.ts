import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterRenderEffect,
  input,
  output,
  viewChild,
} from '@angular/core';
import { Icon } from '@shared/ui/icon/icon';

/** Finestra modale sopra <dialog>: si chiude con Esc o con il pulsante Chiudi. */
@Component({
  selector: 'app-modal',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <dialog #dialog [attr.aria-label]="label()" (close)="closed.emit()">
      <div class="modal-head">
        <h2>{{ label() }}</h2>
        <button type="button" class="close" aria-label="Chiudi" (click)="dialog.close()">
          <app-icon name="close" />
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
      align-items: center;
      gap: 1rem;
      margin-bottom: 1.25rem;
    }
    h2 {
      margin: 0;
    }
    .close {
      display: grid;
      place-items: center;
      width: 2.25rem;
      height: 2.25rem;
      margin-right: -0.5rem;
      padding: 0;
      border: 0;
      border-radius: var(--radius);
      background: none;
      color: var(--color-muted);
      cursor: pointer;
    }
    .close:hover {
      background: var(--color-hover);
      color: var(--color-text);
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
