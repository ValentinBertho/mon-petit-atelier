import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-terms',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="legal-page">
      <div class="legal-container">
        <a routerLink="/home" class="back-link">← Retour à l'accueil</a>

        <h1>Mentions Légales</h1>
        <p class="last-updated">Dernière mise à jour : {{ currentDate }}</p>

        <section>
          <h2>1. Éditeur du Site</h2>
          <p>
            <strong>Raison sociale :</strong> Mon Petit Atelier SAS<br>
            <strong>Capital social :</strong> 10 000 €<br>
            <strong>Siège social :</strong> [Adresse à compléter]<br>
            <strong>RCS :</strong> [Numéro à compléter]<br>
            <strong>SIRET :</strong> [Numéro à compléter]<br>
            <strong>Email :</strong> contact&#64;monpetitatelier.fr<br>
            <strong>Téléphone :</strong> [Numéro à compléter]
          </p>
          <p>
            <strong>Directeur de publication :</strong> [Nom à compléter]
          </p>
        </section>

        <section>
          <h2>2. Hébergement</h2>
          <p>
            Le site est hébergé par :<br>
            <strong>[Nom de l'hébergeur]</strong><br>
            [Adresse de l'hébergeur]<br>
            [Téléphone de l'hébergeur]
          </p>
        </section>

        <section>
          <h2>3. Propriété Intellectuelle</h2>
          <p>
            L'ensemble du contenu de ce site (textes, images, vidéos, design, etc.)
            est la propriété exclusive de Mon Petit Atelier ou de ses partenaires.
          </p>
          <p>
            Toute reproduction, distribution, modification, adaptation, retransmission
            ou publication de ces différents éléments est strictement interdite sans
            l'accord exprès par écrit de Mon Petit Atelier.
          </p>
        </section>

        <section>
          <h2>4. Conditions d'Utilisation</h2>
          <h3>4.1 Inscription</h3>
          <p>
            L'utilisation de certains services du site nécessite une inscription.
            Vous vous engagez à fournir des informations exactes et à jour.
          </p>

          <h3>4.2 Utilisation du Service</h3>
          <p>Vous vous engagez à :</p>
          <ul>
            <li>Utiliser le service de manière conforme à la loi</li>
            <li>Ne pas perturber le fonctionnement du service</li>
            <li>Ne pas usurper l'identité d'autrui</li>
            <li>Respecter les droits de propriété intellectuelle</li>
          </ul>
        </section>

        <section>
          <h2>5. Responsabilité</h2>
          <p>
            Mon Petit Atelier met tout en œuvre pour assurer l'exactitude et la mise à jour
            des informations diffusées sur ce site. Toutefois, Mon Petit Atelier ne peut être
            tenue responsable des erreurs, omissions, ou résultats qui pourraient être obtenus
            suite à un mauvais usage de ces informations.
          </p>
          <p>
            Mon Petit Atelier ne saurait être tenue responsable de dommages matériels liés
            à l'utilisation du site. De plus, l'utilisateur s'engage à accéder au site en
            utilisant un matériel récent, ne contenant pas de virus et avec un navigateur
            de dernière génération mis à jour.
          </p>
        </section>

        <section>
          <h2>6. Liens Hypertextes</h2>
          <p>
            Le site peut contenir des liens hypertextes vers d'autres sites.
            Mon Petit Atelier n'a pas de contrôle sur ces sites et décline toute
            responsabilité quant à leur contenu.
          </p>
        </section>

        <section>
          <h2>7. Protection des Données</h2>
          <p>
            Pour toute information concernant la protection de vos données personnelles,
            veuillez consulter notre
            <a routerLink="/legal/privacy-policy">Politique de Confidentialité</a>.
          </p>
        </section>

        <section>
          <h2>8. Droit Applicable</h2>
          <p>
            Les présentes mentions légales sont régies par le droit français.
            En cas de litige, les tribunaux français seront seuls compétents.
          </p>
        </section>

        <section>
          <h2>9. Contact</h2>
          <p>
            Pour toute question concernant ces mentions légales :<br>
            Email : <a href="mailto:legal@monpetitatelier.fr">legal&#64;monpetitatelier.fr</a>
          </p>
        </section>
      </div>
    </div>
  `,
  styles: [`
    .legal-page {
      min-height: 100vh;
      background: #f8fafc;
      padding: 40px 20px;
    }

    .legal-container {
      max-width: 800px;
      margin: 0 auto;
      background: white;
      padding: 48px;
      border-radius: 12px;
      box-shadow: 0 1px 3px rgba(0,0,0,0.1);
    }

    .back-link {
      display: inline-block;
      margin-bottom: 24px;
      color: #667eea;
      text-decoration: none;
      font-weight: 500;

      &:hover {
        text-decoration: underline;
      }
    }

    h1 {
      font-size: 32px;
      font-weight: 700;
      color: #1e293b;
      margin-bottom: 8px;
    }

    .last-updated {
      color: #64748b;
      font-size: 14px;
      margin-bottom: 32px;
    }

    section {
      margin-bottom: 32px;
    }

    h2 {
      font-size: 24px;
      font-weight: 600;
      color: #1e293b;
      margin-top: 32px;
      margin-bottom: 16px;
    }

    h3 {
      font-size: 18px;
      font-weight: 600;
      color: #334155;
      margin-top: 20px;
      margin-bottom: 12px;
    }

    p {
      line-height: 1.7;
      color: #475569;
      margin-bottom: 16px;
    }

    ul {
      margin: 16px 0;
      padding-left: 24px;
    }

    li {
      line-height: 1.7;
      color: #475569;
      margin-bottom: 8px;
    }

    a {
      color: #667eea;
      text-decoration: none;

      &:hover {
        text-decoration: underline;
      }
    }

    strong {
      font-weight: 600;
      color: #1e293b;
    }
  `]
})
export class TermsComponent {
  currentDate = new Date().toLocaleDateString('fr-FR', {
    day: 'numeric',
    month: 'long',
    year: 'numeric'
  });
}
