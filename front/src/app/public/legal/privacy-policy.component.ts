import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { PUBLISHER, formatSiren } from '../../core/legal/publisher';

@Component({
  selector: 'app-privacy-policy',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './privacy-policy.component.html',
  styleUrl: './cgu.component.scss'
})
export class PrivacyPolicyComponent {
  readonly publisher = PUBLISHER;
  readonly siren = formatSiren(PUBLISHER.siren);
  currentDate = new Date().toLocaleDateString('fr-FR', {
    day: 'numeric',
    month: 'long',
    year: 'numeric'
  });
}
