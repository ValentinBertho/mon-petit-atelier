import { computeLanes } from './appointment-lanes';

const at = (id: string, start: string, end: string) => ({
  id, startTime: `2026-11-10T${start}:00`, endTime: `2026-11-10T${end}:00`
});

describe('computeLanes', () => {
  it('places two appointments at the same time side by side', () => {
    const lanes = computeLanes([at('a', '14:00', '15:00'), at('b', '14:00', '15:00')]);
    expect(lanes.get('a')).toEqual({ lane: 0, lanes: 2 });
    expect(lanes.get('b')).toEqual({ lane: 1, lanes: 2 });
  });

  it('keeps the full width for an appointment that overlaps nothing', () => {
    const lanes = computeLanes([at('a', '09:00', '10:00'), at('b', '10:00', '11:00')]);
    expect(lanes.get('a')).toEqual({ lane: 0, lanes: 1 });
    expect(lanes.get('b')).toEqual({ lane: 0, lanes: 1 });
  });

  it('reuses a freed column inside a chain of overlaps', () => {
    // a 9-11, b 9:30-10, c 10:15-10:45 : c fits under b, the cluster stays 2 wide.
    const lanes = computeLanes([at('a', '09:00', '11:00'), at('b', '09:30', '10:00'), at('c', '10:15', '10:45')]);
    expect(lanes.get('a')).toEqual({ lane: 0, lanes: 2 });
    expect(lanes.get('b')).toEqual({ lane: 1, lanes: 2 });
    expect(lanes.get('c')).toEqual({ lane: 1, lanes: 2 });
  });

  it('counts an appointment without end time as one hour', () => {
    const lanes = computeLanes([{ id: 'a', startTime: '2026-11-10T14:00:00' }, at('b', '14:30', '14:45')]);
    expect(lanes.get('a')?.lanes).toBe(2);
  });
});
