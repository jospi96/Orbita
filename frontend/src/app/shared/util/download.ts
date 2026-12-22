import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { ApiConfiguration } from '@core/api/generated/api-configuration';
import { map, Observable } from 'rxjs';

const FALLBACK_NAME = 'documento';

/** Scarica un file dalle API: passa da HttpClient perché serve il token di accesso. */
@Injectable({ providedIn: 'root' })
export class Downloads {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ApiConfiguration);

  /** @param path percorso delle API, con gli eventuali `{parametri}` già sostituiti */
  save(path: string, params: Record<string, string> = {}): Observable<void> {
    return this.http
      .get(this.config.rootUrl + path, { params, observe: 'response', responseType: 'blob' })
      .pipe(
        map((response) => {
          const header = response.headers.get('Content-Disposition') ?? '';
          const name = /filename="?([^";]+)"?/.exec(header)?.[1] ?? FALLBACK_NAME;
          const url = URL.createObjectURL(response.body!);
          const link = document.createElement('a');
          link.href = url;
          link.download = name;
          link.click();
          URL.revokeObjectURL(url);
        }),
      );
  }
}
