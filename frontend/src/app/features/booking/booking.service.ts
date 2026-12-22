import { Injectable, inject } from '@angular/core';
import { Observable, switchMap } from 'rxjs';
import {
  AppointmentResponse,
  IdentifyCustomerRequest,
  LocationResponse,
  OperatorProposalResponse,
  ServiceResponse,
} from '@core/api/generated/models';
import {
  AgendaAppuntamentiService,
  AgendaCatalogoService,
  AgendaPrenotazioneService,
  ClientiService,
  SediService,
} from '@core/api/generated/services';

export type CustomerForm = Required<IdentifyCustomerRequest>;

export interface BookingChoice {
  locationId: string;
  operatorId: string;
  startsAt: string;
  serviceIds: string[];
}

/** Chiamate della prenotazione online, sopra il client generato dall'OpenAPI. */
@Injectable({ providedIn: 'root' })
export class BookingService {
  private readonly locationsApi = inject(SediService);
  private readonly catalogApi = inject(AgendaCatalogoService);
  private readonly bookingApi = inject(AgendaPrenotazioneService);
  private readonly customersApi = inject(ClientiService);
  private readonly appointmentsApi = inject(AgendaAppuntamentiService);

  locations(): Observable<LocationResponse[]> {
    return this.locationsApi.locationList();
  }

  services(): Observable<ServiceResponse[]> {
    return this.catalogApi.catalogServices();
  }

  operators(locationId: string, serviceIds: string[]): Observable<OperatorProposalResponse> {
    return this.bookingApi.bookingOperators({ locationId, serviceIds });
  }

  slots(
    locationId: string,
    operatorId: string,
    date: string,
    serviceIds: string[],
  ): Observable<string[]> {
    return this.bookingApi.bookingSlots({ locationId, operatorId, date, serviceIds, online: true });
  }

  /**
   * Riconosce il cliente (o lo registra) e prenota a suo nome dal canale web. Con la sessione del suo
   * account l'appuntamento compare subito nell'area cliente.
   */
  book(
    customer: CustomerForm,
    choice: BookingChoice,
    session?: string,
  ): Observable<AppointmentResponse> {
    return this.customersApi.customerIdentify({ body: customer }).pipe(
      switchMap(({ id }) =>
        this.appointmentsApi.appointmentBook({
          'X-Shop-Account': session,
          body: { ...choice, customerId: id, channel: 'WEB', force: false },
        }),
      ),
    );
  }
}
