import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';

export type AdminContactType = 'WORKSHOP_REQUEST' | 'GARAGE' | 'CLIENT' | 'OTHER';

export interface AdminMessage {
  id: string;
  direction: 'OUTBOUND' | 'INBOUND';
  status: 'SENT' | 'FAILED' | 'RECEIVED';
  fromEmail?: string;
  fromName?: string;
  toEmail?: string;
  subject?: string;
  body: string;
  attachmentNames?: string;
  sentByName?: string;
  errorMessage?: string;
  createdAt: string;
}

export interface AdminConversation {
  id: string;
  subject: string;
  contactEmail: string;
  contactName?: string;
  contactType: AdminContactType;
  workshopRequestId?: string;
  garageId?: string;
  userId?: string;
  archived: boolean;
  unreadCount: number;
  lastMessageAt?: string;
  lastMessagePreview?: string;
  lastMessageDirection?: 'OUTBOUND' | 'INBOUND';
  createdAt: string;
  replyAddress?: string;
  messages?: AdminMessage[];
}

export interface AdminContactSuggestion {
  type: AdminContactType;
  label: string;
  detail: string;
  email: string;
  workshopRequestId?: string;
  garageId?: string;
  userId?: string;
}

export interface AdminInboxStatus {
  from: string;
  receivingEnabled: boolean;
  unread: number;
}

export interface NewAdminConversation {
  contactType?: AdminContactType;
  email?: string;
  name?: string;
  workshopRequestId?: string;
  garageId?: string;
  userId?: string;
  subject: string;
  body: string;
}

export const CONTACT_TYPE_LABELS: Record<AdminContactType, string> = {
  WORKSHOP_REQUEST: 'Demande',
  GARAGE: 'Atelier',
  CLIENT: 'Client',
  OTHER: 'Autre'
};

/** Messagerie de l'équipe Mon Petit Atelier (espace admin). */
@Injectable({ providedIn: 'root' })
export class AdminInboxService {
  private http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/admin/inbox`;

  /** Conversations avec une réponse non lue, pour le menu. */
  readonly unread = signal(0);

  status(): Observable<AdminInboxStatus> {
    return this.http.get<AdminInboxStatus>(`${this.base}/status`).pipe(tap(s => this.unread.set(s.unread)));
  }

  refreshUnread(): void {
    this.status().subscribe({ error: () => {} });
  }

  list(filter: 'inbox' | 'unread' | 'archived', q = ''): Observable<AdminConversation[]> {
    let params = new HttpParams().set('filter', filter);
    if (q.trim()) params = params.set('q', q.trim());
    return this.http.get<AdminConversation[]>(`${this.base}/conversations`, { params });
  }

  findForContact(contact: { email?: string; workshopRequestId?: string; garageId?: string }): Observable<AdminConversation[]> {
    let params = new HttpParams();
    if (contact.workshopRequestId) params = params.set('workshopRequestId', contact.workshopRequestId);
    else if (contact.garageId) params = params.set('garageId', contact.garageId);
    else if (contact.email) params = params.set('email', contact.email);
    return this.http.get<AdminConversation[]>(`${this.base}/conversations`, { params });
  }

  get(id: string): Observable<AdminConversation> {
    return this.http.get<AdminConversation>(`${this.base}/conversations/${id}`);
  }

  start(request: NewAdminConversation): Observable<AdminConversation> {
    return this.http.post<AdminConversation>(`${this.base}/conversations`, request);
  }

  reply(id: string, body: string): Observable<AdminMessage> {
    return this.http.post<AdminMessage>(`${this.base}/conversations/${id}/messages`, { body });
  }

  update(id: string, changes: { archived?: boolean; unread?: boolean }): Observable<AdminConversation> {
    return this.http.patch<AdminConversation>(`${this.base}/conversations/${id}`, changes);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/conversations/${id}`);
  }

  searchContacts(q: string): Observable<AdminContactSuggestion[]> {
    return this.http.get<AdminContactSuggestion[]>(`${this.base}/contacts`, { params: new HttpParams().set('q', q) });
  }
}
