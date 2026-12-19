import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AppointmentResponse } from '@core/api/generated/models';
import { BookingService, CustomerForm } from './booking.service';

describe('BookingService', () => {
  const customer: CustomerForm = {
    firstName: 'Mario',
    lastName: 'Rossi',
    phone: '3331234567',
    email: '',
    privacyConsent: true,
    marketingConsent: false,
  };

  it('identifies the customer and books from the web channel', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    let booked: AppointmentResponse | undefined;

    TestBed.inject(BookingService)
      .book(customer, {
        locationId: 'l1',
        operatorId: 'o1',
        startsAt: '2026-12-21T09:00:00Z',
        serviceIds: ['s1'],
      })
      .subscribe((a) => (booked = a));

    const identify = http.expectOne('/api/v1/customers/identify');
    expect(identify.request.body).toEqual(customer);
    identify.flush({
      id: 'c1',
      firstName: 'Mario',
      lastName: 'Rossi',
      registered: false,
      onlineBookingBlocked: false,
    });

    const book = http.expectOne('/api/v1/agenda/appointments');
    expect(book.request.body).toEqual({
      locationId: 'l1',
      operatorId: 'o1',
      startsAt: '2026-12-21T09:00:00Z',
      serviceIds: ['s1'],
      customerId: 'c1',
      channel: 'WEB',
      force: false,
    });
    book.flush({ id: 'a1' });

    expect(booked?.id).toBe('a1');
    http.verify();
  });
});
