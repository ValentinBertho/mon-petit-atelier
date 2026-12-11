import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface OriginRow {
  key: string;
  label: string;
  requests: number;
  opened: number;
  eligible: number;
  activeAt30Days: number;
}

export interface Origins {
  referrals: OriginRow[];
  campaigns: OriginRow[];
  total: number;
  trackedSince: string | null;
}

export interface TrialFunnel {
  key: string;
  label: string;
  trials: number;
  used: number;
  requests: number;
  activeGarages: number;
}

export interface Trials {
  periodDays: number;
  total: TrialFunnel;
  byType: TrialFunnel[];
  trackedSince: string | null;
}

export interface NpsComment {
  score: number;
  comment: string;
  garageId: string;
  garageName: string | null;
  createdAt: string;
}

export interface NpsSummary {
  periodDays: number;
  responses: number;
  dismissed: number;
  promoters: number;
  passives: number;
  detractors: number;
  score: number | null;
  distribution: number[];
  comments: NpsComment[];
}

export interface VersionRow {
  version: string;
  latest: boolean;
  staff: number;
  clients: number;
  admins: number;
}

export interface OutdatedAccount {
  userId: string;
  name: string;
  email: string;
  role: string;
  garageId: string | null;
  garageName: string | null;
  version: string;
  seenAt: string;
}

export interface Versions {
  periodDays: number;
  latest: string | null;
  accounts: number;
  versions: VersionRow[];
  outdated: OutdatedAccount[];
  trackedSince: string | null;
}

export interface KpiHistory {
  columns: { key: string; label: string }[];
  weeks: { weekStart: string; values: Record<string, number> }[];
}

export interface FollowUpRule {
  key: string;
  label: string;
  enabled: boolean;
  templateKey: string;
  sentCount: number;
  updatedBy: string | null;
  updatedAt: string | null;
}

export interface FollowUpSend {
  ruleKey: string;
  ruleLabel: string;
  garageId: string;
  garageName: string | null;
  conversationId: string | null;
  sent: boolean;
  createdAt: string;
}

export interface AlertSettings {
  enabled: boolean;
  threshold: number;
  windowMinutes: number;
  recipientConfigured: boolean;
  lastSentAt: string | null;
}

/** Croissance et robustesse (lot 3 de l'admin) : un appel par bloc. */
@Injectable({ providedIn: 'root' })
export class AdminGrowthService {
  private http = inject(HttpClient);
  private base = `${environment.apiUrl}/admin/growth`;

  origins(): Observable<Origins> { return this.http.get<Origins>(`${this.base}/origins`); }
  trials(): Observable<Trials> { return this.http.get<Trials>(`${this.base}/trials`); }
  nps(days = 365): Observable<NpsSummary> {
    return this.http.get<NpsSummary>(`${this.base}/nps`, { params: new HttpParams().set('days', days) });
  }
  versions(): Observable<Versions> { return this.http.get<Versions>(`${this.base}/versions`); }
  history(): Observable<KpiHistory> { return this.http.get<KpiHistory>(`${this.base}/history`); }
  historyCsv(): Observable<Blob> { return this.http.get(`${this.base}/history.csv`, { responseType: 'blob' }); }

  followUpRules(): Observable<FollowUpRule[]> { return this.http.get<FollowUpRule[]>(`${this.base}/follow-up-rules`); }
  updateFollowUpRule(ruleKey: string, change: { enabled?: boolean; templateKey?: string }): Observable<FollowUpRule[]> {
    return this.http.put<FollowUpRule[]>(`${this.base}/follow-up-rules/${ruleKey}`, change);
  }
  followUpSends(): Observable<FollowUpSend[]> { return this.http.get<FollowUpSend[]>(`${this.base}/follow-up-sends`); }

  alertSettings(): Observable<AlertSettings> { return this.http.get<AlertSettings>(`${this.base}/alert-settings`); }
  updateAlertSettings(change: { enabled?: boolean; threshold?: number }): Observable<AlertSettings> {
    return this.http.put<AlertSettings>(`${this.base}/alert-settings`, change);
  }
}
