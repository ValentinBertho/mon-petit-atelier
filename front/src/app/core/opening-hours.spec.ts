import { Availability } from './models/appointment.model';
import { PublicClosure } from './models/garage.model';
import { closureNotices, openingStatus, slotWords, weekHours } from './opening-hours';

describe('horaires de la page publique', () => {
  const range = (dayOfWeek: string, startTime: string, endTime: string, active = true) =>
    ({ dayOfWeek, startTime, endTime, active }) as Availability;

  /** Du lundi au vendredi, fermé entre midi et deux. */
  const hours = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'].flatMap(day => [
    range(day, '14:00:00', '18:30:00'),
    range(day, '08:00:00', '12:00:00')
  ]);
  const christmas = { date: '2026-12-25', holiday: 'Noël' };
  const text = (now: string, closures: PublicClosure[] = [christmas]) =>
    openingStatus(hours, closures, new Date(now))?.text.replace(/\u00a0/g, ' ');

  it('dit si l\'atelier est ouvert en ce moment, à l\'heure de Paris', () => {
    // 9 h 05 à Paris l'hiver, 8 h 05 en temps universel.
    expect(text('2026-12-23T08:05:00Z')).toBe('Ouvert, ferme à 12 h');
    expect(text('2026-12-23T11:00:00Z')).toBe('Fermé, ouvre à 14 h');
    expect(text('2026-12-23T17:29:00Z')).toBe('Ouvert, ferme à 18 h 30');
    expect(text('2026-12-23T17:30:00Z')).toBe('Fermé, ouvre demain à 8 h');
    // 9 h 05 à Paris l'été, 7 h 05 en temps universel.
    expect(text('2026-07-01T07:05:00Z')).toBe('Ouvert, ferme à 12 h');
  });

  it('tient compte des jours fériés et des congés', () => {
    expect(text('2026-12-24T18:00:00Z')).toBe('Fermé, ouvre lundi à 8 h');
    expect(text('2026-12-25T09:00:00Z')).toBe('Fermé aujourd\'hui (Noël), ouvre lundi à 8 h');
    const holidays = ['2026-12-25', '2026-12-28', '2026-12-29', '2026-12-30', '2026-12-31', '2027-01-01']
      .map(date => ({ date, holiday: null }));
    expect(text('2026-12-24T18:00:00Z', holidays)).toBe('Fermé, ouvre le lundi 4 janvier à 8 h');
  });

  it('ne dit rien si l\'atelier n\'a pas saisi ses horaires', () => {
    expect(openingStatus([], [])).toBeNull();
    expect(openingStatus([range('MONDAY', '08:00:00', '12:00:00', false)], [])).toBeNull();
  });

  it('donne une ligne par jour, les plages dans l\'ordre, le jour fermé compris', () => {
    const week = weekHours(hours, [christmas], new Date('2026-12-23T08:00:00Z'));
    expect(week.length).toBe(7);
    expect(week[2]).toEqual({ label: 'Mercredi', ranges: ['8\u00a0h – 12\u00a0h', '14\u00a0h – 18\u00a0h\u00a030'], today: true });
    expect(week[4].ranges.length).toBe(2);
    expect(week[6]).toEqual({ label: 'Dimanche', ranges: [], today: false });
    // Le jour de Noël, les horaires habituels du vendredi seraient faux.
    expect(weekHours(hours, [christmas], new Date('2026-12-25T08:00:00Z'))[4].ranges).toEqual([]);
  });

  it('réunit deux plages qui se touchent', () => {
    const week = weekHours([range('MONDAY', '12:00:00', '18:00:00'), range('MONDAY', '08:00:00', '12:00:00')], []);
    expect(week[0].ranges).toEqual(['8\u00a0h – 18\u00a0h']);
  });

  it('annonce les fermetures à venir par période, sans les jours où l\'atelier n\'ouvre jamais', () => {
    const now = new Date('2026-12-23T08:00:00Z');
    // Le 26 et le 27 sont un week-end.
    const closures = [christmas, { date: '2026-12-26', holiday: 'Saint-Étienne' }, { date: '2027-01-01', holiday: 'Jour de l\'An' }];
    expect(closureNotices(hours, closures, now)).toEqual(['Vendredi 25 décembre (Noël)', 'Vendredi 1er janvier (Jour de l\'An)']);

    const leave = ['2026-12-25', '2026-12-28', '2026-12-29', '2027-01-04'].map(date => ({ date, holiday: null }));
    expect(closureNotices(hours, leave, now)).toEqual(['Du vendredi 25 au mardi 29 décembre', 'Lundi 4 janvier']);
  });

  it('dit la prochaine place en mots, à l\'heure de l\'atelier', () => {
    const slot = (date: string, hour: string) => ({ date, startTime: `${date}T${hour}:00`, endTime: '' });
    const now = new Date('2026-12-23T23:30:00Z');
    expect(slotWords(slot('2026-12-24', '08:00'), now)).toEqual({ day: "aujourd'hui", hour: '8\u00a0h' });
    expect(slotWords(slot('2026-12-25', '14:30'), now)).toEqual({ day: 'demain', hour: '14\u00a0h\u00a030' });
    expect(slotWords(slot('2026-12-28', '08:00'), now).day).toBe('lundi 28 décembre');
  });
});
