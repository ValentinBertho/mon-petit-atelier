import { splitForLunchBreak } from './onboarding-wizard.component';

describe('splitForLunchBreak', () => {
  const lunch = { startTime: '12:00', endTime: '14:00' };

  it('coupe une journée complète en matin et après-midi', () => {
    expect(splitForLunchBreak({ startTime: '08:00', endTime: '18:00' }, lunch)).toEqual([
      { startTime: '08:00', endTime: '12:00' },
      { startTime: '14:00', endTime: '18:00' },
    ]);
  });

  it('laisse entière une matinée qui finit avant la pause', () => {
    expect(splitForLunchBreak({ startTime: '08:00', endTime: '12:00' }, lunch)).toEqual([
      { startTime: '08:00', endTime: '12:00' },
    ]);
  });

  it('ne coupe rien sans pause', () => {
    expect(splitForLunchBreak({ startTime: '08:00', endTime: '18:00' }, null)).toEqual([
      { startTime: '08:00', endTime: '18:00' },
    ]);
  });
});
