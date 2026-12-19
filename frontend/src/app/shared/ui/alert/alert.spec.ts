import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Alert, AlertTone } from './alert';

@Component({
  imports: [Alert],
  template: `<app-alert [tone]="tone()">Testo</app-alert>`,
})
class Host {
  readonly tone = signal<AlertTone>('error');
}

describe('Alert', () => {
  it('announces errors immediately and other messages politely', async () => {
    const fixture = TestBed.createComponent(Host);
    await fixture.whenStable();
    const alert = (fixture.nativeElement as HTMLElement).querySelector('app-alert')!;
    expect(alert.getAttribute('role')).toBe('alert');
    expect(alert.textContent).toBe('Testo');

    fixture.componentInstance.tone.set('success');
    await fixture.whenStable();
    expect(alert.getAttribute('role')).toBe('status');
    expect(alert.classList).toContain('alert--success');
  });
});
