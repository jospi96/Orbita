import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ClientResponse } from '@core/api/generated/models';
import { ConsulenzaClientiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ClientEditor } from './client-editor';

/** Aziende clienti con i loro referenti. */
@Component({
  selector: 'app-clients-section',
  imports: [FormsModule, Alert, ClientEditor],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <div class="head">
        <div class="filters-row">
          <label class="field">
            Cerca
            <input
              type="search"
              placeholder="Nome, partita IVA o referente"
              [ngModel]="query()"
              (ngModelChange)="query.set($event)"
            />
          </label>
          <label class="check">
            <input type="checkbox" [ngModel]="inactive()" (ngModelChange)="inactive.set($event)" />
            Mostra anche i non attivi
          </label>
        </div>
        <button class="btn btn--primary" type="button" (click)="editing.set({ client: null })">
          Nuovo cliente
        </button>
      </div>
      <div class="card">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Azienda</th>
              <th scope="col">Partita IVA</th>
              <th scope="col">Referenti</th>
              <th scope="col">Pagamento</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (c of visible(); track c.id) {
              <tr>
                <td>
                  <span class="name">{{ c.name }}</span>
                  @if (!c.active) {
                    <span class="badge">Non attivo</span>
                  }
                  <small class="muted">{{ c.city ?? '' }}</small>
                </td>
                <td>{{ c.vatId ?? 'Da completare' }}</td>
                <td>{{ contacts(c) }}</td>
                <td>{{ c.paymentDays }} giorni{{ c.endOfMonth ? ' fine mese' : '' }}</td>
                <td class="actions">
                  <button
                    class="btn btn--ghost btn--small"
                    type="button"
                    (click)="editing.set({ client: c })"
                  >
                    Modifica
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">
                  {{ clients().length ? 'Nessun cliente trovato.' : 'Nessun cliente ancora.' }}
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (editing(); as target) {
      <app-client-editor
        [client]="target.client"
        (saved)="onSaved($event)"
        (closed)="editing.set(null)"
      />
    }
  `,
  styles: `
    .head,
    .filters-row {
      display: flex;
      flex-wrap: wrap;
      gap: 1rem;
      align-items: end;
    }
    .head {
      justify-content: space-between;
    }
    .filters-row .field {
      min-width: 16rem;
    }
    .check {
      padding-bottom: 0.6rem;
    }
    .name {
      font-weight: 500;
      margin-right: 0.4rem;
    }
    td small {
      display: block;
    }
  `,
})
export class ClientsSection implements OnInit {
  private readonly api = inject(ConsulenzaClientiService);

  protected readonly clients = signal<ClientResponse[]>([]);
  protected readonly query = signal('');
  protected readonly inactive = signal(false);
  /** Azienda aperta nella scheda; `client` nullo per una nuova. */
  protected readonly editing = signal<{ client: ClientResponse | null } | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly visible = computed(() => {
    const words = this.query().toLowerCase().split(/\s+/).filter(Boolean);
    return this.clients().filter((c) => {
      const text = [c.name, c.vatId, c.city, ...c.contacts.map((x) => x.name)]
        .join(' ')
        .toLowerCase();
      return (c.active || this.inactive()) && words.every((w) => text.includes(w));
    });
  });

  ngOnInit(): void {
    this.api.clientCompanyList().subscribe({
      next: (list) => this.clients.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected contacts(client: ClientResponse): string {
    return client.contacts.map((c) => c.name).join(', ');
  }

  protected onSaved(saved: ClientResponse): void {
    this.editing.set(null);
    this.clients.update((list) =>
      [...list.filter((c) => c.id !== saved.id), saved].sort((a, b) =>
        a.name.localeCompare(b.name),
      ),
    );
  }
}
