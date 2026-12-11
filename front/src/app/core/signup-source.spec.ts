import { cleanCampaign, rememberCampaign, rememberedCampaign, rememberTrial, rememberedTrial } from './signup-source';

describe('signup-source', () => {
  beforeEach(() => localStorage.clear());

  it('garde une valeur courte et rejette une adresse', () => {
    expect(cleanCampaign('Salon-Rennes')).toBe('salon-rennes');
    expect(cleanCampaign('https://exemple.fr/?a=1')).toBeNull();
    expect(cleanCampaign('')).toBeNull();
  });

  it('mémorise la campagne et le jeton d essai valides seulement', () => {
    rememberCampaign('facebook_nov');
    rememberTrial('court');
    expect(rememberedCampaign()).toBe('facebook_nov');
    expect(rememberedTrial()).toBeNull();
    rememberTrial('a1b2c3d4e5f6a7b8c9d0');
    expect(rememberedTrial()).toBe('a1b2c3d4e5f6a7b8c9d0');
  });
});
