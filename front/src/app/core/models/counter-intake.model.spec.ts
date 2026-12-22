import { describeVehicle, parseVehicleText, splitFullName } from './counter-intake.model';

describe('Accueil rapide : lecture de la saisie', () => {
  it('reconnaît la plaque où qu\'elle soit, tirets ou non', () => {
    for (const text of ['AB-123-CD Peugeot 208', 'ab123cd peugeot 208', 'Peugeot 208 AB 123 CD', 'Peugeot 208, AB-123-CD']) {
      const vehicle = parseVehicleText(text, false);
      expect(vehicle.registrationNumber).toBe('AB-123-CD');
      expect(vehicle.brand?.toLowerCase()).toBe('peugeot');
      expect(vehicle.model).toBe('208');
    }
  });

  it('accepte une ancienne plaque et une plaque étrangère tapée en premier', () => {
    expect(parseVehicleText('1234 AB 56 Renault Clio', false)).toEqual(
      jasmine.objectContaining({ registrationNumber: '1234 AB 56', brand: 'Renault', model: 'Clio' }));
    expect(parseVehicleText('1-ABC-234 VW Golf', false)).toEqual(
      jasmine.objectContaining({ registrationNumber: '1-ABC-234', brand: 'VW', model: 'Golf' }));
  });

  it('ne prend pas un modèle pour une plaque', () => {
    expect(parseVehicleText('Honda CBR600RR', false).registrationNumber).toBeNull();
    expect(parseVehicleText('Peugeot 208', false).registrationNumber).toBeNull();
    expect(parseVehicleText('', false)).toEqual({ registrationNumber: null, brand: null, model: null, vehicleType: 'AUTO' });
  });

  it('garde une marque en deux mots', () => {
    expect(parseVehicleText('AB-123-CD Alfa Romeo Giulia', false)).toEqual(
      jasmine.objectContaining({ brand: 'Alfa Romeo', model: 'Giulia' }));
  });

  it('ne cherche pas de plaque sur un vélo', () => {
    const bike = parseVehicleText('Trek Domane SL5', true);
    expect(bike).toEqual({ registrationNumber: null, brand: 'Trek', model: 'Domane SL5', vehicleType: 'CYCLE' });
    expect(describeVehicle(bike)).toBe('Trek Domane SL5');
  });

  it('sépare prénom et nom, et refuse un seul mot', () => {
    expect(splitFullName(' Julie  Le Goff ')).toEqual({ firstName: 'Julie', lastName: 'Le Goff' });
    expect(splitFullName('Robin')).toBeNull();
  });
});
