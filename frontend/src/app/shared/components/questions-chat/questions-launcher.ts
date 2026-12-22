import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { Icon } from '@shared/ui/icon/icon';
import { QuestionsChat, QuestionsCustomer, QuestionsText, fill } from './questions-chat';

/**
 * Icona della chat, ferma in basso a destra mentre la pagina scorre: apre la chat in una finestra e
 * segnala le risposte arrivate a finestra chiusa.
 */
@Component({
  selector: 'app-questions-launcher',
  imports: [Icon, QuestionsChat],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="corner">
      @if (!opened() && chat.unread()) {
        <button class="notice" type="button" role="status" (click)="open()">
          {{ t('Hai una nuova risposta') }}
        </button>
      }
      <button
        class="launcher"
        type="button"
        aria-haspopup="dialog"
        [attr.aria-label]="t('Domande')"
        [title]="t('Domande')"
        (click)="open()"
      >
        <app-icon name="chat" />
        @if (chat.unread(); as count) {
          <span class="count">{{ count }}</span>
        }
      </button>
    </div>
    <dialog #dialog [attr.aria-label]="t('Domande')" (close)="opened.set(false)" closedby="any">
      <app-questions-chat
        #chat
        [visible]="opened()"
        [customer]="customer()"
        [session]="session()"
        [language]="language()"
        [translate]="translate()"
        [problem]="problem()"
      >
        <button
          class="close"
          type="button"
          [attr.aria-label]="t('Chiudi')"
          (click)="dialog.close()"
        >
          <app-icon name="close" />
        </button>
      </app-questions-chat>
    </dialog>
  `,
  styles: `
    .corner {
      position: fixed;
      right: max(1.25rem, env(safe-area-inset-right));
      bottom: max(1.25rem, env(safe-area-inset-bottom));
      z-index: 20;
      display: flex;
      align-items: center;
      gap: 0.75rem;
    }
    button {
      cursor: pointer;
    }
    .launcher {
      position: relative;
      display: grid;
      place-items: center;
      width: 3.5rem;
      height: 3.5rem;
      padding: 0;
      border: 0;
      border-radius: 50%;
      background: var(--color-primary);
      box-shadow: 0 6px 20px rgb(15 23 28 / 25%);
      color: var(--color-on-primary);
    }
    .launcher app-icon {
      font-size: 1.75rem;
    }
    .count {
      position: absolute;
      top: -0.2rem;
      right: -0.2rem;
      display: grid;
      place-items: center;
      min-width: 1.4rem;
      height: 1.4rem;
      padding: 0 0.3rem;
      border: 2px solid var(--color-surface);
      border-radius: 1rem;
      background: var(--color-danger);
      color: #fff;
      font-size: 0.75rem;
      font-weight: 600;
    }
    .notice {
      padding: 0.6rem 0.9rem;
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
      background: var(--color-surface);
      box-shadow: 0 6px 20px rgb(15 23 28 / 15%);
      color: var(--color-text);
      font: inherit;
      font-weight: 500;
    }
    dialog {
      position: fixed;
      inset: auto 1.25rem 1.25rem auto;
      width: min(26rem, calc(100vw - 2.5rem));
      max-width: none;
      max-height: calc(100dvh - 2.5rem);
      margin: 0;
      padding: 0;
      overflow: auto;
      border: 0;
      border-radius: calc(var(--radius) * 1.5);
      background: none;
    }
    .close {
      display: grid;
      place-items: center;
      width: 2.25rem;
      height: 2.25rem;
      margin-left: auto;
      padding: 0;
      border: 0;
      border-radius: var(--radius);
      background: none;
      color: var(--color-muted);
    }
    .close:hover {
      background: var(--color-hover);
      color: var(--color-text);
    }
    @media (max-width: 36rem) {
      dialog {
        inset: auto 0.5rem 0.5rem;
        width: auto;
        max-height: calc(100dvh - 1rem);
      }
    }
  `,
})
export class QuestionsLauncher {
  readonly customer = input<QuestionsCustomer | null>(null);
  readonly session = input<string | null>(null);
  readonly language = input('it');
  readonly translate = input<(text: QuestionsText, ...values: string[]) => string>(fill);
  readonly problem = input.required<(error: unknown) => string>();

  protected readonly opened = signal(false);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  protected t(text: QuestionsText): string {
    return this.translate()(text);
  }

  protected open(): void {
    const el = this.dialog().nativeElement;
    // jsdom non implementa showModal: nei test basta l'attributo open.
    if (typeof el.showModal === 'function') {
      el.showModal();
    } else {
      el.setAttribute('open', '');
    }
    this.opened.set(true);
  }
}
