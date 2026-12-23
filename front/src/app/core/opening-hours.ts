import { Availability, NearestSlot } from './models/appointment.model';
import { PublicClosure } from './models/garage.model';

export interface DayHours {
  label: string;
  /** « 8 h – 12 h », une entrée par plage. Vide : fermé. */
  ranges: string[];
  today: boolean;
}

export interface OpeningStatus {
  open: boolean;
  text: string;
}

const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
const LABELS = ['Lundi', 'Mardi', 'Mercredi', 'Jeudi', 'Vendredi', 'Samedi', 'Dimanche'];
/** L'API annonce les fermetures sur soixante jours. */
const HORIZON_DAYS = 60;

/** Horaires de la semaine, un jour par ligne. Une fermeture prévue aujourd'hui les remplace. */
export function weekHours(hours: Availability[], closures: PublicClosure[], now = new Date()): DayHours[] {
  const { date } = parisTime(now);
  return DAYS.map((day, index) => {
    const today = index === dayIndex(date);
    const closed = today && isClosure(closures, date);
    return {
      label: LABELS[index],
      ranges: closed ? [] : rangesOn(hours, day).map(r => `${formatHour(r.start)} – ${formatHour(r.end)}`),
      today
    };
  });
}

/** « Ouvert, ferme à 12 h », « Fermé, ouvre demain à 8 h ». `null` si l'atelier n'a pas saisi d'horaires. */
export function openingStatus(hours: Availability[], closures: PublicClosure[], now = new Date()): OpeningStatus | null {
  if (!hours.some(h => h.active)) return null;
  const { date, time } = parisTime(now);
  const opensOn = (day: string) => isClosure(closures, day) ? [] : rangesOn(hours, DAYS[dayIndex(day)]);

  const current = opensOn(date).find(r => r.start <= time && time < r.end);
  if (current) return { open: true, text: `Ouvert, ferme à ${formatHour(current.end)}` };

  const holiday = closures.find(c => c.date === date)?.holiday;
  const closed = holiday ? `Fermé aujourd'hui (${holiday})` : 'Fermé';
  for (let i = 0; i <= HORIZON_DAYS; i++) {
    const day = addDays(date, i);
    const next = opensOn(day).find(r => i > 0 || r.start > time);
    if (next) {
      const when = i === 0 ? '' : i === 1 ? 'demain ' : i < 7 ? `${LABELS[dayIndex(day)].toLowerCase()} ` : `le ${formatDay(day)} `;
      return { open: false, text: `${closed}, ouvre ${when}à ${formatHour(next.start)}` };
    }
  }
  return { open: false, text: closed };
}

/**
 * Fermetures à venir, en clair : « Jeudi 25 décembre (Noël) », « Du lundi 3 au vendredi 21 août ».
 * Un jour où l'atelier n'ouvre jamais n'est pas annoncé, et ne coupe pas une période en deux.
 */
export function closureNotices(hours: Availability[], closures: PublicClosure[], now = new Date()): string[] {
  const { date: today } = parisTime(now);
  const opensUsually = (date: string) => rangesOn(hours, DAYS[dayIndex(date)]).length > 0;
  const periods: { first: string; last: string; holiday: string | null }[] = [];

  for (const closure of closures) {
    if (closure.date <= today || !opensUsually(closure.date)) continue;
    const previous = periods.at(-1);
    let next = previous && addDays(previous.last, 1);
    while (next && next < closure.date && !opensUsually(next)) next = addDays(next, 1);
    if (previous && next === closure.date) previous.last = closure.date;
    else periods.push({ first: closure.date, last: closure.date, holiday: closure.holiday });
  }

  return periods.map(({ first, last, holiday }) => {
    if (first === last) return capitalize(formatDay(first)) + (holiday ? ` (${holiday})` : '');
    const sameMonth = first.substring(0, 7) === last.substring(0, 7);
    return `Du ${sameMonth ? formatDay(first).split(' ').slice(0, 2).join(' ') : formatDay(first)} au ${formatDay(last)}`;
  });
}

/** « aujourd'hui », « demain », « jeudi 8 janvier », et « 8 h 30 ». */
export function slotWords(slot: NearestSlot, now = new Date()): { day: string; hour: string } {
  const { date } = parisTime(now);
  const day = slot.date === date ? "aujourd'hui" : slot.date === addDays(date, 1) ? 'demain' : formatDay(slot.date);
  return { day, hour: formatHour(slot.startTime.substring(11, 16)) };
}

/** Date du jour à l'atelier. */
export function parisDate(now = new Date()): string {
  return parisTime(now).date;
}

/** Date et heure à l'atelier, quel que soit le réglage du téléphone : « 2026-12-24 », « 09:05 ». */
function parisTime(now: Date): { date: string; time: string } {
  const [date, time] = new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'Europe/Paris', dateStyle: 'short', timeStyle: 'short'
  }).format(now).split(' ');
  return { date, time };
}

/** Plages d'un jour dans l'ordre, celles qui se touchent réunies. */
function rangesOn(hours: Availability[], day: string): { start: string; end: string }[] {
  const ranges: { start: string; end: string }[] = [];
  hours
    .filter(h => h.active && h.dayOfWeek === day)
    .map(h => ({ start: h.startTime.substring(0, 5), end: h.endTime.substring(0, 5) }))
    .sort((a, b) => a.start.localeCompare(b.start))
    .forEach(range => {
      const previous = ranges.at(-1);
      if (!previous || range.start > previous.end) ranges.push(range);
      else if (range.end > previous.end) previous.end = range.end;
    });
  return ranges;
}

function isClosure(closures: PublicClosure[], date: string): boolean {
  return closures.some(c => c.date === date);
}

/** « 08:00 » devient « 8 h », « 13:30 » devient « 13 h 30 ». */
function formatHour(time: string): string {
  const [hour, minute] = time.split(':');
  return `${Number(hour)}\u00a0h` + (minute === '00' ? '' : `\u00a0${minute}`);
}

/** « jeudi 25 décembre » */
function formatDay(date: string): string {
  return atNoon(date)
    .toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', timeZone: 'UTC' })
    .replace(' 1 ', ' 1er ');
}

function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** Lundi = 0. */
function dayIndex(date: string): number {
  return (atNoon(date).getUTCDay() + 6) % 7;
}

function addDays(date: string, days: number): string {
  const result = atNoon(date);
  result.setUTCDate(result.getUTCDate() + days);
  return result.toISOString().substring(0, 10);
}

function atNoon(date: string): Date {
  return new Date(`${date}T12:00:00Z`);
}
