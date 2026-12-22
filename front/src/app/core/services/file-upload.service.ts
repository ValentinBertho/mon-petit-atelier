import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, from, map, switchMap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { shrinkPhoto } from '../photo-shrink';

@Injectable({ providedIn: 'root' })
export class FileUploadService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  upload(file: File): Observable<string> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<{ url: string }>(`${this.apiUrl}/upload`, formData)
      .pipe(map(res => res.url));
  }

  /** Une photo prise au téléphone : réduite avant l'envoi. */
  uploadPhoto(file: File): Observable<string> {
    return from(shrinkPhoto(file)).pipe(switchMap(photo => this.upload(photo)));
  }
}
