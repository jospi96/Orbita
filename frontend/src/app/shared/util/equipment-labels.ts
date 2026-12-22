import {
  AssignedEquipmentResponse,
  EquipmentRequestResponse,
  LoanStock,
} from '@core/api/generated/models';

type RequestStatus = EquipmentRequestResponse['status'];
type Urgency = EquipmentRequestResponse['urgency'];
type Kind = EquipmentRequestResponse['kind'];
export type ReturnOutcome = NonNullable<AssignedEquipmentResponse['outcome']>;

export const EQUIPMENT_REQUEST_STATUS: Record<RequestStatus, { label: string; badge: string }> = {
  PENDING: { label: 'In attesa', badge: 'badge badge--warning' },
  ESCALATED: { label: 'In attesa dell’amministratore', badge: 'badge badge--warning' },
  APPROVED: { label: 'Approvata, in consegna', badge: 'badge badge--success' },
  DELIVERED: { label: 'Consegnata', badge: 'badge' },
  REJECTED: { label: 'Rifiutata', badge: 'badge badge--danger' },
  CANCELLED: { label: 'Annullata', badge: 'badge' },
};

export const EQUIPMENT_URGENCY: readonly { code: Urgency; label: string }[] = [
  { code: 'LOW', label: 'Bassa' },
  { code: 'NORMAL', label: 'Normale' },
  { code: 'HIGH', label: 'Alta' },
];

export const EQUIPMENT_KIND: Record<Kind, string> = {
  HARDWARE: 'Hardware',
  LICENSE: 'Licenza',
  OTHER: 'Altro',
};

export const RETURN_OUTCOME: Record<ReturnOutcome, string> = {
  RETURNED: 'Restituito',
  DAMAGED: 'Guasto',
  LOST: 'Perso',
};

/** "2 liberi", o niente se la giacenza dell'articolo non si segue. */
export function freeLabel(item: LoanStock): string {
  if (item.free === null) {
    return '';
  }
  return item.free === 1 ? '1 libero' : `${item.free} liberi`;
}
