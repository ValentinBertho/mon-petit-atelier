import { invoiceDeliveryMessage, quoteDeliveryMessage } from './email-delivery.model';

describe('messages d\'envoi', () => {
  it('annonce un envoi seulement s\'il a eu lieu', () => {
    expect(quoteDeliveryMessage('SENT').level).toBe('success');
    expect(quoteDeliveryMessage('NO_ADDRESS').level).toBe('warning');
    expect(quoteDeliveryMessage('FAILED').level).toBe('warning');
    expect(quoteDeliveryMessage(undefined).level).toBe('warning');
  });

  it('dit que la facture est émise même sans e-mail', () => {
    expect(invoiceDeliveryMessage('NO_ADDRESS').text).toContain('Facture émise');
  });
});
