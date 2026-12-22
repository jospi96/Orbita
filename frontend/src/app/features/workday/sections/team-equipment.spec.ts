import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { EquipmentRequestResponse } from '@core/api/generated/models';
import { TeamEquipment } from './team-equipment';

const CHAIR: EquipmentRequestResponse = {
  id: 'r1',
  employeeId: 'e1',
  employeeName: 'Ada Rossi',
  kind: 'OTHER',
  variantId: null,
  licenseId: null,
  name: 'Sedia',
  motive: 'Mal di schiena',
  urgency: 'NORMAL',
  estimatedCost: null,
  askedOn: '2027-03-01',
  status: 'PENDING',
  approvedBy: null,
  decidedBy: null,
  reason: null,
  supplyNote: null,
  ready: false,
  decidable: true,
};

async function open(...requests: EquipmentRequestResponse[]) {
  await TestBed.configureTestingModule({
    imports: [TeamEquipment],
    providers: [provideHttpClient(), provideHttpClientTesting()],
  }).compileComponents();
  const fixture = TestBed.createComponent(TeamEquipment);
  await fixture.whenStable();
  const http = TestBed.inject(HttpTestingController);
  http.expectOne((r) => r.url.endsWith('/team-equipment-requests')).flush(requests);
  await fixture.whenStable();
  const element = fixture.nativeElement as HTMLElement;
  const click = async (label: string) => {
    [...element.querySelectorAll('button')].find((b) => b.textContent.trim() === label)?.click();
    await fixture.whenStable();
  };
  return { fixture, http, element, click };
}

describe('TeamEquipment', () => {
  it('asks the cost before approving a request without one', async () => {
    const { http, element, click } = await open(CHAIR);
    await click('Approva');
    http.expectNone((r) => r.url.endsWith('/decision'));
    expect(element.querySelector('input[name=cost]')).not.toBeNull();
  });

  it('approves a license at once and tells when the administrator has to decide', async () => {
    const { fixture, http, element, click } = await open(
      { ...CHAIR, kind: 'LICENSE', name: 'Editor' },
      { ...CHAIR, id: 'r2', name: 'Server', approvedBy: 'Lea', decidable: false },
    );
    expect(element.textContent).toContain('Aspetta l’amministratore');
    await click('Approva');
    const call = http.expectOne((r) => r.url.endsWith('/r1/decision'));
    expect(call.request.body).toEqual({ approved: true });
    call.flush({ ...CHAIR, status: 'ESCALATED' });
    await fixture.whenStable();
    expect(element.textContent).toContain('passata all’amministratore');
  });
});
