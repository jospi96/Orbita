import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ProfileForm } from './profile-form';

describe('ProfileForm', () => {
  it('keeps the place of residence apart from the local taxes due', async () => {
    await TestBed.configureTestingModule({
      imports: [ProfileForm],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(ProfileForm);
    fixture.componentRef.setInput('employeeId', 'ada');
    fixture.componentRef.setInput('year', 2026);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http
      .expectOne((r) => r.url.endsWith('/profiles/ada/2026'))
      .flush({
        region: 'Lombardia',
        town: null,
        otherIncome: 0,
        otherDeductions: 0,
        bonuses: true,
        fixedTerm: false,
        dues: { region: 120, town: 30, townAdvance: 10 },
        opening: { fromMonth: 1 },
      });
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
    const values = [...(fixture.nativeElement as HTMLElement).querySelectorAll('input')].map(
      (i) => i.value,
    );
    expect(values.slice(0, 2)).toEqual(['Lombardia', '']);
    expect(values).toContain('120');
  });
});
