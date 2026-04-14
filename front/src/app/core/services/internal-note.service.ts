import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface InternalNote {
  id: string;
  content: string;
  entityType: string;
  entityId: string;
  authorName: string;
  important: boolean;
  createdAt: string;
  updatedAt: string;
}

@Injectable({ providedIn: 'root' })
export class InternalNoteService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getNotes(garageId: string, entityType: string, entityId: string): Observable<InternalNote[]> {
    const params = new HttpParams()
      .set('entityType', entityType)
      .set('entityId', entityId);
    return this.http.get<InternalNote[]>(`${this.apiUrl}/garages/${garageId}/notes`, { params });
  }

  createNote(garageId: string, entityType: string, entityId: string, content: string, important = false): Observable<InternalNote> {
    return this.http.post<InternalNote>(`${this.apiUrl}/garages/${garageId}/notes`, {
      entityType,
      entityId,
      content,
      important
    });
  }

  updateNote(garageId: string, noteId: string, content: string, important: boolean): Observable<InternalNote> {
    return this.http.patch<InternalNote>(`${this.apiUrl}/garages/${garageId}/notes/${noteId}`, { content, important });
  }

  deleteNote(garageId: string, noteId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/notes/${noteId}`);
  }
}
