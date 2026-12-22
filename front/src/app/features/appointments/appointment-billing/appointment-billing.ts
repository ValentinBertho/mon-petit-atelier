import { Appointment } from '../../../core/models/appointment.model';
import { Quote } from '../../../core/models/quote.model';

/** Le prix d'une prestation est affiché TTC au client ; la facture s'enregistre en HT. */
export function unitPriceHtFromTtc(amountTtc: number, tvaRate: number): number {
  return Math.round((amountTtc / (1 + tvaRate / 100)) * 100) / 100;
}

/** « Vidange · Peugeot 308 - AB-123-CD » : la facture dit sur quel véhicule on est intervenu. */
export function appointmentLineDescription(appointment: Appointment): string {
  return [appointment.serviceName || 'Prestation', appointment.vehicleInfo].filter(Boolean).join(' · ');
}

/**
 * Devis à facturer pour ce rendez-vous : signé au plus tard le jour même. Un devis signé après la
 * visite (diagnostic, puis devis) porte sur des travaux à venir.
 */
export function quoteToBill(quote: Quote | null, appointment: Appointment): Quote | null {
  if (!quote || quote.status !== 'ACCEPTED' || !quote.signedAt) return null;
  return quote.signedAt.slice(0, 10) <= appointment.endTime.slice(0, 10) ? quote : null;
}
