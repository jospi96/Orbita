import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { DefaultLayout } from './default-layout';

describe('DefaultLayout', () => {
  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [DefaultLayout],
      providers: [provideRouter([])],
    }).compileComponents();
  });

  it('shows the public navigation to anonymous visitors', async () => {
    const fixture = TestBed.createComponent(DefaultLayout);
    await fixture.whenStable();
    const links = (fixture.nativeElement as HTMLElement).querySelectorAll('header a');
    expect(Array.from(links).map((a) => a.textContent?.trim())).toEqual(['Prenota', 'Accedi']);
  });
});
