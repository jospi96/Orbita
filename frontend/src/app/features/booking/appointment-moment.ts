import { MyAppointmentResponse } from '@core/api/generated/models';

/** Giorno e ora nel fuso della sede, es. "giovedì 24 dicembre, 10:00". */
export function appointmentMoment(
  appointment: Pick<MyAppointmentResponse, 'startsAt' | 'timeZone'>,
): string {
  const at = new Date(appointment.startsAt);
  const timeZone = appointment.timeZone;
  const day = new Intl.DateTimeFormat('it', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    timeZone,
  }).format(at);
  const time = new Intl.DateTimeFormat('it', { timeStyle: 'short', timeZone }).format(at);
  return `${day}, ${time}`;
}
