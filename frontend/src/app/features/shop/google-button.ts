import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  inject,
  input,
  output,
} from '@angular/core';

interface GoogleIdentity {
  initialize(options: {
    client_id: string;
    callback: (response: { credential: string }) => void;
  }): void;
  renderButton(host: HTMLElement, options: Record<string, string>): void;
}

const SCRIPT = 'https://accounts.google.com/gsi/client';

let loading: Promise<GoogleIdentity> | null = null;

/** Carica una volta sola la libreria di accesso di Google. */
function loadGoogle(): Promise<GoogleIdentity> {
  loading ??= new Promise<GoogleIdentity>((resolve, reject) => {
    const script = document.createElement('script');
    script.src = SCRIPT;
    script.async = true;
    script.onload = () =>
      resolve(
        (window as unknown as { google: { accounts: { id: GoogleIdentity } } }).google.accounts.id,
      );
    script.onerror = () => {
      loading = null;
      reject(new Error('Google non risponde'));
    };
    document.head.appendChild(script);
  });
  return loading;
}

/** Pulsante "Accedi con Google": restituisce il token da far verificare al backend. */
@Component({
  selector: 'app-google-button',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: ``,
  styles: `
    :host {
      display: block;
      min-height: 2.6rem;
    }
  `,
})
export class GoogleButton {
  readonly clientId = input.required<string>();
  readonly credential = output<string>();

  constructor() {
    const host = inject<ElementRef<HTMLElement>>(ElementRef);
    afterNextRender(() => {
      loadGoogle()
        .then((google) => {
          google.initialize({
            client_id: this.clientId(),
            callback: (response) => this.credential.emit(response.credential),
          });
          google.renderButton(host.nativeElement, { theme: 'outline', size: 'large' });
        })
        // Senza Google restano email e password.
        .catch(() => undefined);
    });
  }
}
