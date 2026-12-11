import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { environment } from '../../../environments/environment';

/** « Recommanderiez-vous Mon Petit Atelier ? » : demandé au gérant, jamais à un mécanicien. */
@Injectable({ providedIn: 'root' })
export class NpsService {
  private http = inject(HttpClient);
  private base = `${environment.apiUrl}/nps`;

  shouldAsk(): Observable<boolean> {
    return this.http.get<{ show: boolean }>(`${this.base}/prompt`).pipe(map(r => !!r.show));
  }

  answer(score: number, comment: string): Observable<void> {
    return this.http.post<void>(this.base, { score, comment: comment.trim() || null });
  }

  dismiss(): Observable<void> {
    return this.http.post<void>(`${this.base}/dismiss`, {});
  }
}
