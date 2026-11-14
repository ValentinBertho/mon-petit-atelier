import { Component, Input } from '@angular/core';
import { ModalComponent } from '../modal/modal.component';

export type HelpVideo = 'reservation' | 'commercial' | 'client';

const VIDEOS: Record<HelpVideo, { title: string; duration: string }> = {
  reservation: { title: 'La réservation en ligne', duration: '48 s' },
  commercial: { title: 'Devis et factures', duration: '46 s' },
  client: { title: "L'espace client", duration: '48 s' }
};

/**
 * Bouton « Voir en vidéo » qui ouvre une vidéo courte dans une fenêtre.
 * Rien n'est téléchargé avant le clic : la balise <video> n'existe que fenêtre ouverte.
 */
@Component({
  selector: 'app-video-help',
  standalone: true,
  imports: [ModalComponent],
  templateUrl: './video-help.component.html',
  styleUrl: './video-help.component.scss'
})
export class VideoHelpComponent {
  @Input({ required: true }) video!: HelpVideo;
  /** Version atelier vélo plutôt que garage auto */
  @Input() bike = false;
  /** Texte du bouton ; par défaut « Voir en vidéo » */
  @Input() label = 'Voir en vidéo';

  open = false;

  get title(): string { return VIDEOS[this.video].title; }
  get duration(): string { return VIDEOS[this.video].duration; }
  get src(): string { return `media/${this.video}-${this.bike ? 'velo' : 'auto'}.mp4`; }
  get poster(): string { return `assets/video/${this.video}-${this.bike ? 'velo' : 'auto'}-poster.jpg`; }
}
