import { notificationLink } from './notification.model';

describe('notificationLink', () => {
  it('ouvre la fiche concernée', () => {
    expect(notificationLink({ linkType: 'QUOTE', linkId: 'q1' })).toEqual(['/quotes', 'q1']);
    expect(notificationLink({ linkType: 'APPOINTMENT', linkId: 'a1' })).toEqual(['/appointments', 'a1']);
  });

  it("ne mène nulle part sans lien (anciennes notifications) ou avec un type inconnu", () => {
    expect(notificationLink({})).toBeNull();
    expect(notificationLink({ linkType: 'QUOTE', linkId: null })).toBeNull();
    expect(notificationLink({ linkType: 'UNKNOWN', linkId: 'x' })).toBeNull();
  });
});
