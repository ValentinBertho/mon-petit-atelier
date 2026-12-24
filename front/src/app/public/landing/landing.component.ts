import { rememberCampaign } from '../../core/signup-source';
import { AfterViewInit, Component, ElementRef, OnInit, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/services/auth.service';
import { YourGarageComponent } from './your-garage.component';
import { ToastService } from '../../shared/components/toast/toast.service';

const ICON_OPEN = '<svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round">';

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule, YourGarageComponent],
  templateUrl: './landing.component.html',
  styleUrl: './landing.component.scss'
})
export class LandingComponent implements OnInit, AfterViewInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private sanitizer = inject(DomSanitizer);
  private authService = inject(AuthService);
  private toast = inject(ToastService);

  demoAvailable = false;
  demoLoading = false;
  /** Essai en cours de préparation : garage auto ou atelier vélo. */
  demoLoadingBike = false;

  @ViewChild('presentationVideo') private videoRef?: ElementRef<HTMLVideoElement>;

  currentYear = new Date().getFullYear();
  videoStarted = false;
  /** Vidéo « atelier vélo » plutôt que garage auto (lien direct : #video-velo) */
  bikeVideo = false;

  // Icônes SVG écrites ici, jamais issues d'une saisie : sans bypass, le sanitizer d'Angular retire le <svg>.
  features = [
    {
      icon: ICON_OPEN + '<rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>',
      title: 'Rendez-vous en ligne 24 h/24',
      desc: 'Vos clients choisissent la prestation et le créneau depuis votre page ou un QR code, et confirment avec un code reçu par e-mail. Pas un coup de fil.'
    },
    {
      icon: ICON_OPEN + '<polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>',
      title: 'À traiter aujourd\'hui',
      desc: 'Chaque matin, le tableau de bord vous dit par quoi commencer : pièce en retard, devis sans réponse, travaux à facturer, facture impayée.'
    },
    {
      icon: ICON_OPEN + '<rect x="5" y="2" width="14" height="20" rx="2"/><polyline points="9 10 11 12 15 8"/><line x1="12" y1="18" x2="12.01" y2="18"/></svg>',
      title: 'Inspection sur téléphone',
      desc: 'Sous le capot, point par point : vert, orange, rouge, avec photos. Le client reçoit un rapport clair et le devis qui va avec.'
    },
    {
      icon: ICON_OPEN + '<path d="M12 20h9"/><path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4Z"/></svg>',
      title: 'Devis signés à distance',
      desc: 'Le client accepte et signe son devis du bout du doigt, depuis chez lui. Vous êtes prévenu aussitôt, sans courir après une réponse.'
    },
    {
      icon: ICON_OPEN + '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>',
      title: 'Factures et règlements',
      desc: 'La facture part de l\'ordre de réparation en un clic, au format Factur-X. Acomptes, paiements en plusieurs fois, récap de caisse et export comptable.'
    },
    {
      icon: ICON_OPEN + '<path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>',
      title: 'Espace client et rappels',
      desc: 'Vos clients retrouvent rendez-vous, devis et factures sans mot de passe. Rappels de rendez-vous, de contrôle technique et d\'entretien envoyés tout seuls.'
    }
  ];

  ngOnInit(): void {
    this.bikeVideo = this.route.snapshot.fragment === 'video-velo';
    // Lien de campagne « monpetitatelier.app/?source=salon-rennes » : seule la valeur est gardée.
    rememberCampaign(this.route.snapshot.queryParamMap.get('source'));
    this.authService.isDemoAvailable().subscribe({
      next: available => this.demoAvailable = available,
      error: () => this.demoAvailable = false
    });
  }

  startDemo(bike = false): void {
    if (this.demoLoading) return;
    this.demoLoading = true;
    this.demoLoadingBike = bike;
    this.authService.startDemo(bike).subscribe({
      next: () => this.router.navigate(['/dashboard']),
      error: err => {
        this.demoLoading = false;
        this.toast.error(err?.error?.message || 'Impossible d\'ouvrir l\'atelier d\'essai. Réessayez dans un instant.');
      }
    });
  }

  featureIcons: SafeHtml[] = this.features.map(f => this.sanitizer.bypassSecurityTrustHtml(f.icon));

  workflow = [
    {
      step: '1',
      title: 'Demandez votre accès',
      description: 'Quelques informations sur votre atelier. Vous recevez vos accès par e-mail sous 24 à 48 h ouvrées.'
    },
    {
      step: '2',
      title: 'Paramétrez en 15 minutes',
      description: 'Un assistant vous guide : prestations, horaires, SIRET et mentions légales. Le reste se règle en chemin.'
    },
    {
      step: '3',
      title: 'Partagez votre lien',
      description: 'Affichez le QR code au comptoir, ajoutez le lien à votre fiche Google : les réservations arrivent dans votre agenda.'
    }
  ];

  faqs = [
    {
      q: 'Combien ça coûte ?',
      a: 'Rien pendant la bêta. Les tarifs définitifs vous seront annoncés au moins 30 jours avant toute facturation, et vous pourrez partir sans frais avant leur entrée en vigueur.'
    },
    {
      q: 'Dois-je installer un logiciel ?',
      a: 'Non. Mon Petit Atelier fonctionne dans le navigateur, sur ordinateur, tablette et téléphone. Sur téléphone, vous pouvez l\'ajouter à l\'écran d\'accueil comme une application.'
    },
    {
      q: 'Est-ce adapté à un atelier moto ou vélo ?',
      a: 'Oui. Vous choisissez votre type d\'atelier (automobile, moto, vélo ou multi-activité), et le PV de réception s\'adapte au véhicule déposé.'
    },
    {
      q: 'Et mes mécaniciens ?',
      a: 'Chaque mécanicien a son propre compte. Il voit l\'agenda, les ordres de réparation et les inspections, mais ni les factures ni le chiffre d\'affaires.'
    },
    {
      q: 'Suis-je prêt pour la facture électronique ?',
      a: 'Vos factures émises sont au format Factur-X, avec les mentions demandées par la réforme. Leur transmission par une plateforme agréée, obligatoire pour les petites entreprises en septembre 2027, se fera avec la plateforme de votre choix.'
    },
    {
      q: 'Mes données sont-elles en sécurité ?',
      a: 'Oui. Elles sont hébergées en Europe (Pays-Bas), chiffrées en transit, et les plus sensibles (plaques, numéros de série, IBAN) le sont aussi au repos. Conforme RGPD.'
    }
  ];

  ngAfterViewInit(): void {
    // Liens partagés « monpetitatelier.app/#video » et « /#video-velo » : le router ne fait pas défiler seul.
    const fragment = this.route.snapshot.fragment;
    if (fragment === 'video' || fragment === 'video-velo') {
      setTimeout(() => this.scrollToVideo(), 0);
    }
    // Lien au bas de la page de chaque garage.
    if (fragment === 'votre-garage') {
      setTimeout(() => document.getElementById('votre-garage')?.scrollIntoView(), 0);
    }
  }

  playVideo(): void {
    const video = this.videoRef?.nativeElement;
    if (!video) return;
    this.videoStarted = true;
    this.scrollToVideo();
    video.play().catch(() => {
      // Lecture refusée par le navigateur : les contrôles restent affichés pour la lancer à la main.
    });
  }

  selectVideo(bike: boolean): void {
    if (this.bikeVideo === bike) return;
    this.videoRef?.nativeElement.pause();
    this.videoStarted = false;
    this.bikeVideo = bike;
  }

  goToVideo(event: Event): void {
    event.preventDefault();
    this.scrollToVideo();
  }

  onVideoEnded(): void {
    this.videoStarted = false;
    this.videoRef?.nativeElement.load();
  }

  private scrollToVideo(): void {
    const target = document.getElementById('video');
    if (!target) return;
    const rect = target.getBoundingClientRect();
    const alreadyVisible = rect.top >= 80 && rect.bottom <= window.innerHeight;
    if (!alreadyVisible) {
      target.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  }

  openFaq: number | null = null;

  toggleFaq(i: number): void {
    this.openFaq = this.openFaq === i ? null : i;
  }

  // ── Support form ─────────────────────────────────────────────────────────
  supportType: 'bug' | 'question' = 'question';
  supportName = '';
  supportEmail = '';
  supportMessage = '';
  supportSent = false;

  submitSupport(): void {
    if (!this.supportMessage.trim()) return;
    const subject = encodeURIComponent(
      this.supportType === 'bug'
        ? `[Bug] ${this.supportMessage.substring(0, 60)}`
        : `[Question] ${this.supportMessage.substring(0, 60)}`
    );
    const body = encodeURIComponent(
      `De : ${this.supportName || 'Anonyme'} (${this.supportEmail || 'non renseigné'})\n\n${this.supportMessage}`
    );
    window.location.href = `mailto:valentin.bertho@gmail.com?subject=${subject}&body=${body}`;
    this.supportSent = true;
  }
}
