import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export type HealthStatus = 'ok' | 'warn' | 'error' | 'unknown';

export interface HealthDetail {
  label: string;
  value: string | null;
  at: string | null;
  status: HealthStatus;
}

export interface HealthItem {
  key: string;
  label: string;
  status: HealthStatus;
  summary: string;
  details: HealthDetail[];
}

export interface CockpitKpi {
  key: string;
  label: string;
  unit: 'count' | 'eur';
  better: 'up' | 'down';
  help: string;
  target: number | null;
  value?: number;
  previous?: number;
  series?: number[];
  secondary?: string | null;
  trackedSince?: string | null;
  error: string | null;
}

export interface CockpitSignal {
  severity: 'urgent' | 'normal';
  kind: string;
  title: string;
  detail: string;
  since: string | null;
  link: string | null;
  linkLabel: string | null;
}

export interface CockpitSignals {
  signals: CockpitSignal[];
  unavailable: string[];
}

export interface FeedItem {
  category: string;
  text: string;
  count: number;
  at: string;
  link: string | null;
}

@Injectable({ providedIn: 'root' })
export class AdminCockpitService {
  private http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/admin/cockpit`;

  health(): Observable<HealthItem[]> {
    return this.http.get<HealthItem[]>(`${this.base}/health`);
  }

  kpis(): Observable<CockpitKpi[]> {
    return this.http.get<CockpitKpi[]>(`${this.base}/kpis`);
  }

  setTarget(key: string, target: number | null): Observable<void> {
    return this.http.put<void>(`${this.base}/kpis/${key}/target`, { target });
  }

  signals(): Observable<CockpitSignals> {
    return this.http.get<CockpitSignals>(`${this.base}/signals`);
  }

  feed(hours: number, category: string): Observable<FeedItem[]> {
    const params: Record<string, string> = { hours: String(hours) };
    if (category) params['category'] = category;
    return this.http.get<FeedItem[]>(`${this.base}/feed`, { params });
  }
}
