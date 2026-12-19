import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Appointment,
  Customer,
  Location,
  OperatorProposal,
  ServiceOffering,
} from '../../core/api.models';

export interface CustomerForm {
  firstName: string;
  lastName: string;
  phone: string;
  email: string;
  privacyConsent: boolean;
  marketingConsent: boolean;
}

@Injectable({ providedIn: 'root' })
export class BookingApi {
  private readonly http = inject(HttpClient);

  locations(): Observable<Location[]> {
    return this.http.get<Location[]>('/api/locations');
  }

  services(): Observable<ServiceOffering[]> {
    return this.http.get<ServiceOffering[]>('/api/agenda/services');
  }

  operators(locationId: string, serviceIds: string[]): Observable<OperatorProposal> {
    return this.http.get<OperatorProposal>('/api/agenda/booking/operators', {
      params: { locationId, serviceIds },
    });
  }

  slots(locationId: string, operatorId: string, date: string, serviceIds: string[]): Observable<string[]> {
    return this.http.get<string[]>('/api/agenda/booking/slots', {
      params: { locationId, operatorId, date, serviceIds },
    });
  }

  identify(form: CustomerForm): Observable<Customer> {
    return this.http.post<Customer>('/api/customers/identify', form);
  }

  book(body: {
    customerId: string;
    locationId: string;
    operatorId: string;
    startsAt: string;
    serviceIds: string[];
  }): Observable<Appointment> {
    return this.http.post<Appointment>('/api/agenda/appointments', { ...body, channel: 'WEB', force: false });
  }
}
