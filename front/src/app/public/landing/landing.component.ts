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
  features = [
    {
      icon: '📅',
      title: 'Réservation 24/7',
      description: 'Vos clients prennent rendez-vous en ligne à toute heure, même le dimanche soir'
    },
    {
      icon: '👥',
      title: 'Gestion clients complète',
      description: 'Base de données centralisée avec historique complet et documents'
    },
    {
      icon: '📄',
      title: 'Documents professionnels',
      description: 'Génération automatique de devis, ordres de réparation et factures en PDF'
    },
    {
      icon: '💬',
      title: 'Communication intégrée',
      description: 'Messagerie et notifications automatiques pour rester en contact'
    },
    {
      icon: '🏢',
      title: 'Multi-ateliers',
      description: 'Gérez plusieurs garages depuis une seule plateforme'
    },
    {
      icon: '📊',
      title: 'Statistiques temps réel',
      description: 'Dashboard avec KPIs essentiels pour piloter votre activité'
    }
  ];

  benefits = [
    {
      icon: '⏱️',
      stat: '-60%',
      title: 'de temps au téléphone',
      description: 'Plus besoin de gérer les appels pour les prises de rendez-vous'
    },
    {
      icon: '📈',
      stat: '+35%',
      title: 'de rendez-vous',
      description: 'Grâce à la réservation en ligne disponible 24/7'
    },
    {
      icon: '⚡',
      stat: '-50%',
      title: 'de temps administratif',
      description: 'Génération automatique des documents et pré-remplissage intelligent'
    }
  ];

  plans = [
    {
      name: 'Starter',
      price: '49',
      period: 'mois',
      description: 'Parfait pour démarrer',
      features: [
        '1 garage',
        'Jusqu\'à 100 clients',
        'Jusqu\'à 50 RDV/mois',
        'Toutes les fonctionnalités core',
        'Support par email',
        'Onboarding inclus'
      ],
      cta: 'Essayer gratuitement',
      highlighted: false
    },
    {
      name: 'Professional',
      price: '99',
      period: 'mois',
      description: 'Pour garages actifs',
      features: [
        '1 garage',
        'Clients illimités',
        'RDV illimités',
        'Toutes fonctionnalités',
        'Support prioritaire',
        'Formation 2h',
        '3 utilisateurs inclus'
      ],
      cta: 'Essayer gratuitement',
      highlighted: true
    },
    {
      name: 'Premium',
      price: '249',
      period: 'mois',
      description: 'Pour réseaux et groupes',
      features: [
        'Jusqu\'à 5 garages',
        'Multi-ateliers',
        'Clients & RDV illimités',
        'Toutes fonctionnalités + API',
        'Support VIP 24/7',
        'Formation sur site',
        'Utilisateurs illimités'
      ],
      cta: 'Nous contacter',
      highlighted: false
    }
  ];

  testimonials = [
    {
      name: 'Pierre D.',
      role: 'Garage Auto Services, Lyon',
      avatar: '👨‍🔧',
      quote: 'Avant Mon Petit Atelier, je passais 2h/jour au téléphone pour les RDV. Aujourd\'hui, 80% se font en ligne. Je me concentre enfin sur la mécanique !',
      rating: 5
    },
    {
      name: 'Sophie M.',
      role: 'Atelier Moto Passion, Bordeaux',
      avatar: '👩‍🔧',
      quote: 'Le portail client est un vrai plus. Mes clients adorent suivre l\'avancement en temps réel et recevoir les documents par email.',
      rating: 5
    },
    {
      name: 'Marc L.',
      role: 'Réseau Entretien Auto, Île-de-France',
      avatar: '👨‍💼',
      quote: 'Avec 3 garages, c\'était l\'enfer de tout gérer. Mon Petit Atelier centralise tout. Je vois en un coup d\'œil l\'activité de chaque site.',
      rating: 5
    }
  ];

  scrollToSection(sectionId: string): void {
    const element = document.getElementById(sectionId);
    if (element) {
      element.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  }
}
