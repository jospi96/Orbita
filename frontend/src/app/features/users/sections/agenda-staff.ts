import {
  LocationResponse,
  OperatorResponse,
  SkillResponse,
  StaffProfileRequest,
} from '@core/api/generated/models';
import { operatorColor } from '@shared/util/operator-colors';

/** Dati dell'agenda che servono alla sezione Utenti; ci sono solo nelle aziende con l'agenda. */
export interface AgendaContext {
  operators: OperatorResponse[];
  /** Sedi aperte. */
  locations: LocationResponse[];
  skills: SkillResponse[];
}

/** Dati da operatore di un utente, mentre si compilano. */
export interface StaffDraft {
  /** Operatore già in agenda da collegare all'utente; nullo per crearne uno. */
  operatorId: string | null;
  displayName: string;
  locationIds: string[];
  skillIds: string[];
  bookableOnline: boolean;
  color: string;
  shiftsFromOpeningHours: boolean;
}

/** L'operatore di un utente: se per errore ne ha più di uno, quello attivo. */
export function operatorOf(agenda: AgendaContext, userId: string): OperatorResponse | null {
  const own = agenda.operators.filter((o) => o.userId === userId);
  return own.find((o) => o.active) ?? own[0] ?? null;
}

/** Operatore nuovo: lavora nell'unica sede che c'è e sa fare tutto, salvo togliere qualcosa. */
export function newStaffDraft(agenda: AgendaContext): StaffDraft {
  return {
    operatorId: null,
    displayName: '',
    locationIds: agenda.locations.length === 1 ? [agenda.locations[0].id] : [],
    skillIds: agenda.skills.map((s) => s.id),
    bookableOnline: true,
    color: operatorColor(null, agenda.operators.length),
    shiftsFromOpeningHours: true,
  };
}

export function staffDraftOf(agenda: AgendaContext, operator: OperatorResponse): StaffDraft {
  return {
    operatorId: operator.id,
    displayName: operator.displayName,
    locationIds: [...operator.locationIds],
    skillIds: [...operator.skillIds],
    bookableOnline: operator.bookableOnline,
    color: operatorColor(operator.color, agenda.operators.indexOf(operator)),
    shiftsFromOpeningHours: false,
  };
}

export function toStaffRequest(draft: StaffDraft): StaffProfileRequest {
  return {
    ...draft,
    operatorId: draft.operatorId ?? undefined,
    displayName: draft.displayName.trim() || undefined,
    // Con più sedi il server non saprebbe come dividere la settimana.
    shiftsFromOpeningHours: draft.shiftsFromOpeningHours && draft.locationIds.length === 1,
  };
}
