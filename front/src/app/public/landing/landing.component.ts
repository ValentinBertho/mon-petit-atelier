import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './landing.component.html',
  styleUrl: './landing.component.scss'
})
export class LandingComponent {
  currentYear = new Date().getFullYear();
  features = [
    {
      icon: `<svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>`,
      title: 'Rendez-vous en ligne',
      desc: 'Vos clients réservent 24h/24 via votre page publique ou un QR code. Fini les appels manqués.'
    },
    {
      icon: `<svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>`,
      title: 'Ordres de réparation',
      desc: 'Suivez chaque véhicule de l\'entrée à la sortie. Rapport d\'inspection photo intégré.'
    },
    {
      icon: `<svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><line x1="12" y1="1" x2="12" y2="23"/><path d="M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>`,
      title: 'Devis & Facturation PDF',
      desc: 'Générez des devis professionnels, convertissez-les en factures d\'un clic. Export comptable inclus.'
    },
    {
      icon: `<svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>`,
      title: 'Portail client',
      desc: 'Vos clients accèdent à leur historique, devis et factures via un lien sécurisé. Sans mot de passe.'
    },
    {
      icon: `<svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>`,
      title: 'Tableau de bord',
      desc: 'Vue journée, chiffre d\'affaires en temps réel, alertes entretien. Pilotez votre atelier en un coup d\'œil.'
    },
    {
      icon: `<svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07A19.5 19.5 0 0 1 4.69 13a19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 3.6 2.18h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"/></svg>`,
      title: 'Rappels automatiques',
      desc: 'Emails de confirmation, rappels de RDV, relances entretien périodique. Envoyés automatiquement.'
    }
  ];

  workflow = [
    {
      step: '1',
      title: 'Créez votre atelier',
      description: 'Remplissez le formulaire d\'inscription. Nous activons votre compte sous 24h et vous accompagnons dans la configuration initiale.'
    },
    {
      step: '2',
      title: 'Invitez vos clients',
      description: 'Partagez votre lien de réservation ou QR code. Vos clients existants peuvent y accéder dès le premier jour.'
    },
    {
      step: '3',
      title: 'Gérez au quotidien',
      description: 'Planning, OR, devis, factures — tout depuis une seule interface, sur ordinateur comme sur mobile.'
    }
  ];

  pricing = [
    {
      name: 'Découverte',
      price: 'Gratuit',
      period: '1 mois',
      highlight: false,
      cta: 'Commencer gratuitement',
      features: [
        'Toutes les fonctionnalités incluses',
        'Jusqu\'à 50 rendez-vous',
        'Support par email',
        'Sans engagement'
      ]
    },
    {
      name: 'Atelier',
      price: '49 €',
      period: 'par mois HT',
      highlight: true,
      cta: 'Démarrer l\'essai gratuit',
      features: [
        'Rendez-vous illimités',
        'Portail client inclus',
        'Rappels automatiques',
        'Rapports PDF illimités',
        'Support prioritaire',
        'Sans engagement'
      ]
    },
    {
      name: 'Multi-techniciens',
      price: '79 €',
      period: 'par mois HT',
      highlight: false,
      cta: 'Demander un accès',
      features: [
        'Tout le plan Atelier',
        'Jusqu\'à 5 techniciens',
        'Planning mécaniciens',
        'Statistiques avancées',
        'Onboarding personnalisé'
      ]
    }
  ];

  faqs = [
    {
      q: 'Dois-je installer un logiciel ?',
      a: 'Non, Mon Petit Atelier est 100 % en ligne. Accessible depuis n\'importe quel navigateur, ordinateur, tablette ou smartphone.'
    },
    {
      q: 'Mes données sont-elles sécurisées ?',
      a: 'Oui. Vos données sont hébergées en France, chiffrées en transit et au repos. Nous sommes conformes RGPD.'
    },
    {
      q: 'Puis-je importer mes clients existants ?',
      a: 'Oui. Nous vous accompagnons lors de l\'onboarding pour importer vos fiches clients et véhicules depuis votre ancien outil.'
    },
    {
      q: 'Y a-t-il un engagement de durée ?',
      a: 'Aucun. Vous pouvez résilier à tout moment depuis vos paramètres. Pas de frais cachés.'
    }
  ];

  openFaq: number | null = null;

  toggleFaq(i: number): void {
    this.openFaq = this.openFaq === i ? null : i;
  }
}
