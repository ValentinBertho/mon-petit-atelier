import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-privacy-policy',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="legal-page">
      <div class="legal-container">
        <a routerLink="/home" class="back-link">← Retour à l'accueil</a>

        <h1>Politique de Confidentialité</h1>
        <p class="last-updated">Dernière mise à jour : {{ currentDate }}</p>

        <section>
          <h2>1. Introduction</h2>
          <p>
            Mon Petit Atelier s'engage à protéger la vie privée de ses utilisateurs.
            Cette politique de confidentialité explique comment nous collectons, utilisons,
            et protégeons vos données personnelles.
          </p>
        </section>

        <section>
          <h2>2. Données Collectées</h2>
          <h3>2.1 Données d'identification</h3>
          <ul>
            <li>Nom et prénom</li>
            <li>Adresse email</li>
            <li>Numéro de téléphone</li>
            <li>Adresse postale</li>
          </ul>

          <h3>2.2 Données liées aux véhicules</h3>
          <ul>
            <li>Numéro d'immatriculation</li>
            <li>Marque et modèle</li>
            <li>Année et kilométrage</li>
          </ul>

          <h3>2.3 Données de navigation</h3>
          <ul>
            <li>Cookies techniques nécessaires au fonctionnement du site</li>
            <li>Adresse IP (anonymisée)</li>
            <li>Pages visitées</li>
          </ul>
        </section>

        <section>
          <h2>3. Utilisation des Données</h2>
          <p>Vos données sont utilisées pour :</p>
          <ul>
            <li>Gérer votre compte utilisateur</li>
            <li>Traiter vos demandes de rendez-vous</li>
            <li>Créer et gérer des devis et factures</li>
            <li>Communiquer avec vous concernant nos services</li>
            <li>Améliorer nos services</li>
          </ul>
        </section>

        <section>
          <h2>4. Vos Droits (RGPD)</h2>
          <p>Conformément au RGPD, vous disposez des droits suivants :</p>
          <ul>
            <li><strong>Droit d'accès</strong> : Vous pouvez demander l'accès à vos données personnelles</li>
            <li><strong>Droit de rectification</strong> : Vous pouvez corriger vos données inexactes</li>
            <li><strong>Droit à l'effacement</strong> : Vous pouvez demander la suppression de vos données</li>
            <li><strong>Droit à la portabilité</strong> : Vous pouvez recevoir vos données dans un format structuré</li>
            <li><strong>Droit d'opposition</strong> : Vous pouvez vous opposer au traitement de vos données</li>
          </ul>
          <p>
            Pour exercer ces droits, connectez-vous à votre espace personnel ou contactez-nous à
            <a href="mailto:privacy@monpetitatelier.fr">privacy&#64;monpetitatelier.fr</a>
          </p>
        </section>

        <section>
          <h2>5. Sécurité des Données</h2>
          <p>
            Nous mettons en œuvre des mesures de sécurité techniques et organisationnelles
            appropriées pour protéger vos données contre tout accès non autorisé, perte,
            ou altération.
          </p>
        </section>

        <section>
          <h2>6. Conservation des Données</h2>
          <p>
            Vos données sont conservées aussi longtemps que nécessaire pour fournir
            nos services, ou conformément aux obligations légales (généralement 3 ans
            après la dernière interaction).
          </p>
        </section>

        <section>
          <h2>7. Cookies</h2>
          <p>
            Nous utilisons uniquement des cookies techniques nécessaires au fonctionnement
            du site. Vous pouvez gérer vos préférences dans les paramètres de votre navigateur.
          </p>
        </section>

        <section>
          <h2>8. Contact</h2>
          <p>
            Pour toute question concernant cette politique de confidentialité :<br>
            Email : <a href="mailto:privacy@monpetitatelier.fr">privacy&#64;monpetitatelier.fr</a>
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
export class PrivacyPolicyComponent {
  currentDate = new Date().toLocaleDateString('fr-FR', {
    day: 'numeric',
    month: 'long',
    year: 'numeric'
  });
}
