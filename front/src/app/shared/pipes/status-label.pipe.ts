import { Pipe, PipeTransform } from '@angular/core';

const STATUS_LABELS: Record<string, string> = {
  // Appointment
  PENDING: 'À confirmer',
  CONFIRMED: 'Confirmé',
  IN_PROGRESS: 'En cours',
  COMPLETED: 'Terminé',
  CANCELLED: 'Annulé',
  NO_SHOW: 'Non présenté',
  // Quote
  DRAFT: 'Brouillon',
  SENT: 'Envoyé',
  ACCEPTED: 'Accepté',
  REFUSED: 'Refusé',
  EXPIRED: 'Expiré',
  // Invoice
  PAID: 'Payé',
  OVERDUE: 'En retard',
  PARTIALLY_PAID: 'Acompte versé',
  ISSUED: 'Émise',
  // Repair order
  OPEN: 'Ouvert',
  WAITING_PARTS: 'Pièces attendues',
  INVOICED: 'Facturé',
  // Workshop creation request
  APPROVED: 'Approuvée',
  REJECTED: 'Refusée',
  // User roles
  ADMIN: 'Administrateur',
  GARAGE_OWNER: 'Gérant',
  MECHANIC: 'Mécanicien',
  CLIENT: 'Client',
};

@Pipe({ name: 'statusLabel', standalone: true, pure: true })
export class StatusLabelPipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    if (!value) return '—';
    return STATUS_LABELS[value] ?? value;
  }
}
