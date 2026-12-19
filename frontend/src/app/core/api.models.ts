export interface Location {
  id: string;
  name: string;
  address: string | null;
}

export interface ServicePhase {
  name: string;
  durationMinutes: number;
  occupiesOperator: boolean;
}

export interface ServiceOffering {
  id: string;
  name: string;
  categoryId: string | null;
  price: number;
  durationMinutes: number;
  phases: ServicePhase[];
  requiredSkillIds: string[];
}

export interface OperatorOption {
  id: string;
  displayName: string;
}

export interface OperatorProposal {
  proposed: OperatorOption[];
  others: OperatorOption[];
}

export interface Customer {
  id: string;
  firstName: string;
  lastName: string;
  onlineBookingBlocked: boolean;
}

export interface Appointment {
  id: string;
  startsAt: string;
  endsAt: string;
  status: string;
  rejectableUntil: string | null;
}

export interface TenantSummary {
  id: string;
  name: string;
  sector: string;
}
