export type CounterTarget = 'QUOTE' | 'REPAIR_ORDER';

/** Client déjà connu de l'atelier (GET /clients/lookup et /clients/known). */
export interface ClientMatch {
  clientId: string;
  firstName: string;
  lastName: string;
  phone: string | null;
  vehicles: { id: string; label: string; bike: boolean }[];
  matchedVehicleId: string | null;
  appointment: { id: string; startTime: string; serviceName: string | null; vehicleId: string | null } | null;
  /** Ce qui correspond, pour la vérification avant création. */
  reason: 'PLATE' | 'PHONE' | 'NAME' | null;
}

export interface NewVehicleInput {
  registrationNumber: string | null;
  brand: string | null;
  model: string | null;
  vehicleType: 'AUTO' | 'CYCLE';
}

export interface CounterIntakeRequest {
  target: CounterTarget;
  clientId?: string;
  firstName?: string;
  lastName?: string;
  phone?: string;
  newClientConfirmed?: boolean;
  vehicleId?: string;
  newVehicle?: NewVehicleInput;
  demand?: string;
  appointmentId?: string;
}

export interface CounterIntakeResponse {
  documentType: CounterTarget;
  documentId: string;
  alreadyOpen: boolean;
}

/** « Julie Robin » donne prénom et nom ; un seul mot ne suffit pas pour créer une fiche. */
export function splitFullName(value: string): { firstName: string; lastName: string } | null {
  const words = value.trim().split(/\s+/).filter(Boolean);
  if (words.length < 2) return null;
  return { firstName: words[0], lastName: words.slice(1).join(' ') };
}

const CURRENT_PLATE = /(^|[^A-Z0-9])([A-Z]{2})[ -]?(\d{3})[ -]?([A-Z]{2})(?![A-Z0-9])/i;
const OLD_PLATE = /(^|[^A-Z0-9])(\d{2,4})[ -]?([A-Z]{2,3})[ -]?(\d{2}|2[AB])(?![A-Z0-9])/i;

const TWO_WORD_BRANDS = ['alfa romeo', 'aston martin', 'land rover', 'moto guzzi', 'royal enfield', 'harley davidson', 'santa cruz', 'moustache bikes'];

/**
 * « AB-123-CD Peugeot 208 » donne la plaque, la marque et le modèle, dans n'importe quel ordre.
 * Une plaque étrangère est reconnue si elle est tapée en premier. Un vélo n'a pas de plaque.
 */
export function parseVehicleText(text: string, bike: boolean): NewVehicleInput {
  let rest = text.trim().replace(/\s+/g, ' ');
  let registrationNumber: string | null = null;

  if (!bike) {
    const current = rest.match(CURRENT_PLATE);
    const old = current ? null : rest.match(OLD_PLATE);
    const found = current ?? old;
    if (found) {
      registrationNumber = [found[2], found[3], found[4]].join(current ? '-' : ' ').toUpperCase();
      rest = rest.replace(found[0], ' ');
    } else {
      const first = rest.split(' ')[0] ?? '';
      const code = first.replace(/[^a-z0-9]/gi, '');
      if (code.length >= 5 && code.length <= 10 && /[a-z]/i.test(code) && /\d/.test(code)) {
        registrationNumber = first.toUpperCase();
        rest = rest.slice(first.length);
      }
    }
  }

  const words = rest.trim().split(/[\s,;]+/).filter(w => /[a-z0-9]/i.test(w));
  const brandLength = TWO_WORD_BRANDS.includes(words.slice(0, 2).join(' ').toLowerCase()) ? 2 : 1;
  return {
    registrationNumber,
    brand: words.slice(0, brandLength).join(' ') || null,
    model: words.slice(brandLength).join(' ') || null,
    vehicleType: bike ? 'CYCLE' : 'AUTO',
  };
}

/** Ce qui a été compris, montré sous le champ : « Plaque AB-123-CD · Peugeot 208 ». */
export function describeVehicle(vehicle: NewVehicleInput): string {
  const name = [vehicle.brand, vehicle.model].filter(Boolean).join(' ');
  return [vehicle.registrationNumber ? `Plaque ${vehicle.registrationNumber}` : '', name].filter(Boolean).join(' · ');
}

/** Ligne de repérage d'une fiche : téléphone, véhicules, rendez-vous du jour. */
export function describeMatch(match: ClientMatch): string {
  const others = match.vehicles.length - 2;
  return [
    match.phone,
    ...match.vehicles.slice(0, 2).map(v => v.label),
    others > 0 ? `et ${others} autre${others > 1 ? 's' : ''}` : '',
    match.appointment ? `rendez-vous à ${match.appointment.startTime.slice(11, 16)}` : '',
  ].filter(Boolean).join(' · ');
}
