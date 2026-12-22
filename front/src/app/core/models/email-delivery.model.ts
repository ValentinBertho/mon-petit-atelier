/** Ce qu'est devenu l'e-mail demandé (API). */
export type EmailDelivery = 'SENT' | 'NO_ADDRESS' | 'FAILED';

export interface DeliveryMessage {
  level: 'success' | 'warning';
  text: string;
}

/** Message après « Envoyer le devis » : un envoi n'est annoncé que s'il a eu lieu. */
export function quoteDeliveryMessage(delivery: EmailDelivery | undefined): DeliveryMessage {
  switch (delivery) {
    case 'SENT': return { level: 'success', text: 'Devis envoyé par e-mail.' };
    case 'FAILED': return { level: 'warning', text: 'L\'e-mail n\'est pas parti. Vérifiez l\'adresse du client, puis « Plus » > « Renvoyer par e-mail ».' };
    default: return { level: 'warning', text: 'Aucun e-mail envoyé : ce client n\'a pas d\'adresse. Remettez-lui le devis imprimé.' };
  }
}

/** Message après « Émettre la facture ». */
export function invoiceDeliveryMessage(delivery: EmailDelivery | undefined): DeliveryMessage {
  switch (delivery) {
    case 'SENT': return { level: 'success', text: 'Facture émise et envoyée par e-mail.' };
    case 'FAILED': return { level: 'warning', text: 'Facture émise, mais l\'e-mail n\'est pas parti. Remettez-la imprimée au client.' };
    default: return { level: 'warning', text: 'Facture émise. Aucun e-mail envoyé : remettez-la imprimée au client.' };
  }
}
