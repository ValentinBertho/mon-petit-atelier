import { Appointment, isAppointmentToBill } from '../../../core/models/appointment.model';
import { Quote } from '../../../core/models/quote.model';
import { appointmentLineDescription, quoteToBill, unitPriceHtFromTtc } from './appointment-billing';

const finished = (over: Partial<Appointment> = {}): Appointment => ({
  id: 'a1', status: 'COMPLETED', startTime: '2026-12-21T09:00:00', endTime: '2026-12-21T10:00:00',
  serviceName: 'Vidange', vehicleInfo: 'Peugeot 308 - AB-123-CD', ...over
} as Appointment);

describe('Facturer un rendez-vous terminé', () => {
  it('ne concerne que le rendez-vous terminé sans OR actif ni facture', () => {
    expect(isAppointmentToBill(finished())).toBeTrue();
    expect(isAppointmentToBill(finished({ status: 'IN_PROGRESS' }))).toBeFalse();
    expect(isAppointmentToBill(finished({ linkedInvoiceId: 'f1' }))).toBeFalse();
    expect(isAppointmentToBill(finished({ billingWaived: true }))).toBeFalse();
    expect(isAppointmentToBill(finished({ linkedRepairOrderId: 'o1', linkedRepairOrderStatus: 'IN_PROGRESS' }))).toBeFalse();
    expect(isAppointmentToBill(finished({ linkedRepairOrderId: 'o1', linkedRepairOrderStatus: 'CANCELLED' }))).toBeTrue();
  });

  it('reprend la prestation, le véhicule et le prix TTC affiché', () => {
    expect(appointmentLineDescription(finished())).toBe('Vidange · Peugeot 308 - AB-123-CD');
    expect(appointmentLineDescription(finished({ vehicleInfo: '' }))).toBe('Vidange');
    expect(unitPriceHtFromTtc(89, 20)).toBe(74.17);
    expect(unitPriceHtFromTtc(45, 0)).toBe(45);
  });

  it('facture le devis signé au plus tard le jour de la visite', () => {
    const quote = (signedAt: string, status = 'ACCEPTED') => ({ id: 'q1', status, signedAt } as Quote);
    expect(quoteToBill(quote('2026-12-21T16:00:00'), finished())).not.toBeNull();
    expect(quoteToBill(quote('2026-12-22T08:00:00'), finished())).toBeNull();
    expect(quoteToBill(quote('2026-12-20T08:00:00', 'SENT'), finished())).toBeNull();
    expect(quoteToBill(null, finished())).toBeNull();
  });
});
