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
  highlights = [
    'Planning atelier clair en un coup d’œil',
    'Historique véhicule et documents centralisés',
    'Communication client intégrée',
    'Tableau de bord opérationnel et financier'
  ];

  workflow = [
    {
      step: '1',
      title: 'Planifiez',
      description: 'Créez vos RDV en quelques clics et assignez le bon mécanicien.'
    },
    {
      step: '2',
      title: 'Exécutez',
      description: 'Suivez les OR, pièces, échanges client et validations.'
    },
    {
      step: '3',
      title: 'Facturez',
      description: 'Transformez devis/OR en facture et exportez votre journal comptable.'
    }
  ];
}
