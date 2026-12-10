import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface ScoreReason {
  key: string;
  label: string;
  points: number;
  max: number;
  ok: boolean;
  detail: string;
}

export interface AccountScore {
  garageId: string;
  score: number | null;
  reasons: ScoreReason[];
  unavailable: string[];
}

export interface TimelineEvent {
  at: string;
  kind: string;
  text: string;
}

export interface AccountTimeline {
  events: TimelineEvent[];
  unavailable: string[];
}

export interface AccountNote {
  id: string;
  body: string;
  authorName: string | null;
  createdAt: string;
}

export interface AccountTag {
  id: string;
  name: string;
  color: string;
  garageCount?: number;
}

export interface AccountReminder {
  id: string;
  dueDate: string;
  text: string;
  doneAt: string | null;
  createdBy: string | null;
  createdAt: string;
}

export interface EmailTemplate {
  id: string;
  key: string;
  name: string;
  subject: string;
  body: string;
}

export interface TemplateDraft {
  templateKey: string;
  to: string;
  toName: string;
  subject: string;
  body: string;
}

export type FeedbackStatus = 'NEW' | 'IN_PROGRESS' | 'DONE';

export interface UserFeedbackItem {
  id: string;
  type: string;
  typeLabel: string;
  subject: string;
  message: string;
  route: string | null;
  status: FeedbackStatus;
  createdAt: string;
  handledAt: string | null;
  conversationId: string | null;
  userId: string | null;
  userName?: string;
  userRole?: string;
  garageId: string | null;
  garageName: string | null;
}

export const TAG_COLORS = ['grey', 'orange', 'green', 'blue', 'red', 'purple'] as const;

/** Suivi des ateliers par l'équipe : un appel par bloc de la fiche. */
@Injectable({ providedIn: 'root' })
export class AdminAccountService {
  private http = inject(HttpClient);
  private api = `${environment.apiUrl}/admin`;

  scores(): Observable<AccountScore[]> {
    return this.http.get<AccountScore[]>(`${this.api}/accounts/scores`);
  }

  tagsByGarage(): Observable<Record<string, AccountTag[]>> {
    return this.http.get<Record<string, AccountTag[]>>(`${this.api}/accounts/tags`);
  }

  score(garageId: string): Observable<AccountScore> {
    return this.http.get<AccountScore>(`${this.api}/accounts/${garageId}/score`);
  }

  timeline(garageId: string): Observable<AccountTimeline> {
    return this.http.get<AccountTimeline>(`${this.api}/accounts/${garageId}/timeline`);
  }

  notes(garageId: string): Observable<AccountNote[]> {
    return this.http.get<AccountNote[]>(`${this.api}/accounts/${garageId}/notes`);
  }

  addNote(garageId: string, body: string): Observable<AccountNote> {
    return this.http.post<AccountNote>(`${this.api}/accounts/${garageId}/notes`, { body });
  }

  deleteNote(garageId: string, noteId: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/accounts/${garageId}/notes/${noteId}`);
  }

  allTags(): Observable<AccountTag[]> {
    return this.http.get<AccountTag[]>(`${this.api}/tags`);
  }

  createTag(name: string, color: string): Observable<AccountTag> {
    return this.http.post<AccountTag>(`${this.api}/tags`, { name, color });
  }

  updateTag(tagId: string, changes: { name?: string; color?: string }): Observable<AccountTag> {
    return this.http.put<AccountTag>(`${this.api}/tags/${tagId}`, changes);
  }

  deleteTag(tagId: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/tags/${tagId}`);
  }

  garageTags(garageId: string): Observable<AccountTag[]> {
    return this.http.get<AccountTag[]>(`${this.api}/accounts/${garageId}/tags`);
  }

  addTag(garageId: string, tag: { tagId?: string; name?: string }): Observable<AccountTag[]> {
    return this.http.post<AccountTag[]>(`${this.api}/accounts/${garageId}/tags`, tag);
  }

  removeTag(garageId: string, tagId: string): Observable<AccountTag[]> {
    return this.http.delete<AccountTag[]>(`${this.api}/accounts/${garageId}/tags/${tagId}`);
  }

  reminders(garageId: string): Observable<AccountReminder[]> {
    return this.http.get<AccountReminder[]>(`${this.api}/accounts/${garageId}/reminders`);
  }

  addReminder(garageId: string, dueDate: string, text: string): Observable<AccountReminder> {
    return this.http.post<AccountReminder>(`${this.api}/accounts/${garageId}/reminders`, { dueDate, text });
  }

  setReminderDone(garageId: string, reminderId: string, done: boolean): Observable<AccountReminder> {
    return this.http.patch<AccountReminder>(`${this.api}/accounts/${garageId}/reminders/${reminderId}`, { done });
  }

  deleteReminder(garageId: string, reminderId: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/accounts/${garageId}/reminders/${reminderId}`);
  }

  templates(): Observable<EmailTemplate[]> {
    return this.http.get<EmailTemplate[]>(`${this.api}/email-templates`);
  }

  updateTemplate(id: string, changes: Partial<Pick<EmailTemplate, 'name' | 'subject' | 'body'>>): Observable<EmailTemplate> {
    return this.http.put<EmailTemplate>(`${this.api}/email-templates/${id}`, changes);
  }

  preview(garageId: string, key: string): Observable<TemplateDraft> {
    return this.http.get<TemplateDraft>(`${this.api}/accounts/${garageId}/templates/${key}`);
  }

  /** Aucune adresse n'est envoyée : le serveur écrit au gérant de l'atelier. */
  sendTemplate(garageId: string, key: string, subject: string, body: string):
      Observable<{ conversationId: string; to: string; sent: boolean }> {
    return this.http.post<{ conversationId: string; to: string; sent: boolean }>(
      `${this.api}/accounts/${garageId}/templates/${key}/send`, { subject, body });
  }

  feedback(status: string): Observable<UserFeedbackItem[]> {
    return this.http.get<UserFeedbackItem[]>(`${this.api}/feedback`, { params: { status } });
  }

  setFeedbackStatus(id: string, status: FeedbackStatus): Observable<UserFeedbackItem> {
    return this.http.patch<UserFeedbackItem>(`${this.api}/feedback/${id}`, { status });
  }

  replyFeedback(id: string, body: string): Observable<{ conversationId: string }> {
    return this.http.post<{ conversationId: string }>(`${this.api}/feedback/${id}/reply`, { body });
  }
}

/** Libellé et teinte d'un score : on lit d'abord la couleur, puis le chiffre. */
export function scoreLevel(score: number | null | undefined): 'good' | 'mid' | 'low' | 'none' {
  if (score === null || score === undefined) return 'none';
  if (score >= 70) return 'good';
  if (score >= 40) return 'mid';
  return 'low';
}
