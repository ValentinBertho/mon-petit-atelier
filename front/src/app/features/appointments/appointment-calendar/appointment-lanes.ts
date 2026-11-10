/** Position of an appointment among those it overlaps: column `lane` out of `lanes`. */
export interface Lane {
  lane: number;
  lanes: number;
}

interface Timed {
  id: string;
  startTime: string;
  endTime?: string;
}

const DEFAULT_DURATION_MS = 60 * 60 * 1000;

/**
 * Lays out one day's appointments side by side wherever they overlap in time.
 *
 * Appointments are grouped into clusters of overlapping ones; within a cluster each takes the
 * first free column, and every member is drawn at the cluster's width. Two appointments at
 * 14:00 thus get half the column each, while a lone 16:00 keeps the full width.
 */
export function computeLanes(appointments: Timed[]): Map<string, Lane> {
  const items = appointments
    .filter(a => !!a.startTime)
    .map(a => {
      const start = new Date(a.startTime).getTime();
      const end = a.endTime ? new Date(a.endTime).getTime() : start + DEFAULT_DURATION_MS;
      return { id: a.id, start, end: Math.max(end, start + 1) };
    })
    .sort((a, b) => a.start - b.start || b.end - a.end);

  const result = new Map<string, Lane>();
  let cluster: { id: string; lane: number }[] = [];
  let laneEnds: number[] = [];
  let clusterEnd = -Infinity;

  const closeCluster = () => {
    for (const member of cluster) {
      result.set(member.id, { lane: member.lane, lanes: laneEnds.length });
    }
    cluster = [];
    laneEnds = [];
  };

  for (const item of items) {
    if (item.start >= clusterEnd) closeCluster();
    let lane = laneEnds.findIndex(end => end <= item.start);
    if (lane === -1) {
      lane = laneEnds.length;
      laneEnds.push(item.end);
    } else {
      laneEnds[lane] = item.end;
    }
    cluster.push({ id: item.id, lane });
    clusterEnd = Math.max(clusterEnd, item.end);
  }
  closeCluster();
  return result;
}
