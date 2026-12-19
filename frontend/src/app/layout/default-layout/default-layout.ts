import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthSession } from '@core/auth/auth-session';

/**
 * Guscio dell'applicazione: barra in alto e area delle pagine. Le pagine non sanno in quale layout
 * vengono mostrate, cosi' un template diverso (fase 4) sostituisce solo questa cartella.
 */
@Component({
  selector: 'app-default-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './default-layout.html',
  styleUrl: './default-layout.scss',
})
export class DefaultLayout {
  protected readonly session = inject(AuthSession);
  private readonly router = inject(Router);

  protected logout(): void {
    this.session.logout();
    void this.router.navigate(['/prenota']);
  }
}
