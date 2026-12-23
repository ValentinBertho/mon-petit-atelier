/** Lever et coucher du soleil en France, par mois, en heures décimales à l'heure de Paris. */
const SUN = [
  [8.6, 17.5], [8, 18.2], [7.1, 19], [7.1, 20.7], [6.3, 21.4], [6, 21.9],
  [6.2, 21.8], [6.8, 21.1], [7.5, 20.1], [8.2, 19.1], [7.9, 17.3], [8.5, 17]
];

/** Ciel au-dessus de la façade en ce moment, et guirlande du 1er décembre au 6 janvier. */
export function skyAt(now = new Date()): { night: boolean; garlands: boolean } {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone: 'Europe/Paris', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric', hourCycle: 'h23'
  }).formatToParts(now);
  const get = (type: string) => Number(parts.find(p => p.type === type)!.value);
  const month = get('month');
  const hour = get('hour') + get('minute') / 60;
  const [sunrise, sunset] = SUN[month - 1];
  return { night: hour < sunrise || hour >= sunset, garlands: month === 12 || (month === 1 && get('day') <= 6) };
}
