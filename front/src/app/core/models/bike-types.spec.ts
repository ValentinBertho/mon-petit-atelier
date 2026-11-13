import { bikeIdentificationValidator, bikeTypeLabel, newVehiclePayload, vehicleIdentifier } from './bike-types';

describe('bike-types', () => {
  it('identifie un vélo par son numéro de série et une auto par sa plaque', () => {
    expect(vehicleIdentifier({ vehicleType: 'CYCLE', serialNumber: 'GNT1', registrationNumber: '' })).toBe('GNT1');
    expect(vehicleIdentifier({ vehicleType: 'AUTO', registrationNumber: 'AB-123-CD' })).toBe('AB-123-CD');
    expect(vehicleIdentifier(null)).toBe('');
    expect(bikeTypeLabel('MOUNTAIN')).toBe('VTT');
  });

  it('exige la marque ou le numéro de série d’un nouveau vélo', () => {
    const group = (brand: string, serialNumber: string) => ({
      get: (name: string) => ({ value: name === 'brand' ? brand : serialNumber })
    });
    expect(bikeIdentificationValidator(group('', ''))).toEqual({ bikeIdentification: true });
    expect(bikeIdentificationValidator(group('Giant', ''))).toBeNull();
    expect(bikeIdentificationValidator(group('', 'GNT1'))).toBeNull();
  });

  it('n’envoie ni plaque ni type vide pour un vélo', () => {
    const bike = newVehiclePayload({ registrationNumber: 'X', brand: 'Giant', bikeType: '', fuelType: 'Diesel' }, true);
    expect(bike.vehicleType).toBe('CYCLE');
    expect(bike.registrationNumber).toBe('');
    expect(bike.bikeType).toBeNull();
    expect(bike.fuelType).toBe('');
    const car = newVehiclePayload({ registrationNumber: 'AB-123-CD', bikeType: 'ROAD' }, false);
    expect(car.bikeType).toBeNull();
  });
});
