import { Component, OnInit, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { ActivatedRoute } from '@angular/router';
import { environment } from '../../../environments/environment';

/**
 * Page ouverte par le lien « Se désinscrire » des e-mails de relance. La désinscription n'est
 * faite qu'au clic sur le bouton : un simple chargement de la page (aperçu de messagerie,
 * antivirus qui visite les liens) ne doit désinscrire personne.
 */
@Component({
  selector: 'app-unsubscribe',
  standalone: true,
  imports: [],
  templateUrl: './unsubscribe.component.html',
  styleUrl: './unsubscribe.component.scss',
})
export class UnsubscribeComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private http = inject(HttpClient);

  status: 'confirm' | 'sending' | 'done' | 'invalid' | 'error' = 'confirm';
  private token: string | null = null;

  ngOnInit(): void {
    this.token = this.route.snapshot.queryParamMap.get('token');
    if (!this.token) {
      this.status = 'invalid';
    }
  }

  confirm(): void {
    if (!this.token || this.status === 'sending') return;
    this.status = 'sending';
    this.http.post<void>(`${environment.apiUrl}/public/unsubscribe`, null, { params: { token: this.token } }).subscribe({
      next: () => (this.status = 'done'),
      error: (err) => (this.status = err.status === 404 ? 'invalid' : 'error'),
    });
  }
}
