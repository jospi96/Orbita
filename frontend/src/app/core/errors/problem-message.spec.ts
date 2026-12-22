import { HttpErrorResponse } from '@angular/common/http';
import { problemCode, problemMessage } from './problem-message';

describe('problemMessage', () => {
  it('uses the detail written by the backend', () => {
    const error = new HttpErrorResponse({
      status: 409,
      error: {
        title: 'Conflitto',
        detail: 'Orario non piu disponibile',
        code: 'AGENDA_SLOT_TAKEN',
      },
    });
    expect(problemMessage(error)).toBe('Orario non piu disponibile');
    expect(problemCode(error)).toBe('AGENDA_SLOT_TAKEN');
  });

  it('reads the detail of calls without a response body, where it arrives as text', () => {
    const error = new HttpErrorResponse({
      status: 409,
      error: '{"detail": "Ha ancora appuntamenti futuri", "code": "AGENDA_X"}',
    });
    expect(problemMessage(error)).toBe('Ha ancora appuntamenti futuri');
    expect(problemCode(error)).toBe('AGENDA_X');
    expect(problemMessage(new HttpErrorResponse({ status: 500, error: '<html>' }))).toContain(
      'riprova',
    );
  });

  it('explains when the server cannot be reached', () => {
    expect(problemMessage(new HttpErrorResponse({ status: 0 }))).toContain('non raggiungibile');
    // Backend spento o in riavvio dietro il proxy di sviluppo.
    expect(problemMessage(new HttpErrorResponse({ status: 502 }))).toContain('non raggiungibile');
  });

  it('falls back to a generic message', () => {
    expect(problemMessage(new Error('boom'))).toContain('riprova');
    expect(problemCode(new Error('boom'))).toBeNull();
  });
});
