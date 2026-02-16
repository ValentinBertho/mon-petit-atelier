# Configuration des Emails - Mon Petit Atelier

## 🎯 Vue d'ensemble

L'application supporte **deux modes** pour l'envoi d'emails :
- **Mode DEV** (par défaut) : Les emails sont **loggés dans la console** au lieu d'être envoyés
- **Mode PROD** : Les emails sont **réellement envoyés** via SMTP

## 📧 Emails envoyés par l'application

1. **Email de première connexion** - Lors de la création d'un compte via booking public
2. **Email de réinitialisation de mot de passe** - Lors d'une demande "Mot de passe oublié"
3. **Email de confirmation de rendez-vous** - Après la prise d'un RDV

## 🔧 Configuration

### Mode DEV (par défaut)

**Aucune configuration nécessaire !** L'application fonctionne directement.

Les emails seront loggés dans la console avec ce format :

```
════════════════════════════════════════════════════════════════════════
📧 EMAIL (DEV MODE - Not actually sent)
════════════════════════════════════════════════════════════════════════
To: client@example.com
Subject: Bienvenue - Définissez votre mot de passe
════════════════════════════════════════════════════════════════════════
Content:
[HTML content here...]
════════════════════════════════════════════════════════════════════════
```

### Mode PROD

Pour activer l'envoi réel d'emails en production, configurez les variables d'environnement suivantes :

```bash
# Activer l'envoi d'emails
export MAIL_ENABLED=true

# Configuration SMTP
export MAIL_HOST=smtp.gmail.com          # Exemple avec Gmail
export MAIL_PORT=587
export MAIL_USERNAME=votre-email@gmail.com
export MAIL_PASSWORD=votre-mot-de-passe-app

# Informations expéditeur
export MAIL_FROM=noreply@monpetitatelier.com
export MAIL_FROM_NAME="Mon Petit Atelier"
```

#### Exemples de configuration SMTP

##### Gmail
```bash
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=votre-email@gmail.com
MAIL_PASSWORD=votre-mot-de-passe-application  # Créer un "mot de passe d'application"
```

##### SendGrid
```bash
MAIL_HOST=smtp.sendgrid.net
MAIL_PORT=587
MAIL_USERNAME=apikey
MAIL_PASSWORD=votre-api-key-sendgrid
```

##### Mailgun
```bash
MAIL_HOST=smtp.mailgun.org
MAIL_PORT=587
MAIL_USERNAME=postmaster@votre-domaine.mailgun.org
MAIL_PASSWORD=votre-password-mailgun
```

##### Amazon SES
```bash
MAIL_HOST=email-smtp.eu-west-1.amazonaws.com
MAIL_PORT=587
MAIL_USERNAME=votre-smtp-username-ses
MAIL_PASSWORD=votre-smtp-password-ses
```

## 🧪 Test en développement

### Méthode 1 : Logs console (recommandé)
Par défaut, vérifiez simplement les logs de votre application Spring Boot.

### Méthode 2 : Serveur SMTP de test local

Si vous voulez voir les emails dans une vraie interface :

#### Option A : Mailpit (recommandé)
```bash
# Installer avec Docker
docker run -d \
  --name mailpit \
  -p 8025:8025 \
  -p 1025:1025 \
  axllent/mailpit

# Puis configurer :
MAIL_ENABLED=true
MAIL_HOST=localhost
MAIL_PORT=1025
# Pas d'authentification nécessaire

# Interface web : http://localhost:8025
```

#### Option B : MailHog
```bash
# Installer avec Docker
docker run -d \
  --name mailhog \
  -p 8025:8025 \
  -p 1025:1025 \
  mailhog/mailhog

# Configuration identique à Mailpit
# Interface web : http://localhost:8025
```

## 🔍 Dépannage

### L'application ne démarre pas
- Vérifiez que `MAIL_ENABLED=false` (ou non défini)
- Si `MAIL_ENABLED=true`, vérifiez que toutes les variables SMTP sont définies

### Les emails ne sont pas envoyés en prod
- Vérifiez `MAIL_ENABLED=true`
- Vérifiez les credentials SMTP
- Vérifiez les logs de l'application pour les erreurs
- Testez la connexion SMTP avec telnet :
  ```bash
  telnet smtp.example.com 587
  ```

### Gmail : "Authentification échouée"
- Activez l'authentification à deux facteurs
- Créez un "mot de passe d'application" spécifique
- N'utilisez **pas** votre mot de passe Gmail principal

## 📝 Fichiers concernés

- `back/src/main/resources/application.yml` - Configuration
- `back/src/main/java/com/monpetitatelier/config/MailProperties.java` - Propriétés mail
- `back/src/main/java/com/monpetitatelier/config/MailConfiguration.java` - Configuration conditionnelle
- `back/src/main/java/com/monpetitatelier/service/EmailService.java` - Service d'envoi d'emails

## 🚀 Changement de mode

### Passer en mode PROD
```bash
export MAIL_ENABLED=true
export MAIL_HOST=smtp.votre-provider.com
export MAIL_PORT=587
export MAIL_USERNAME=votre-username
export MAIL_PASSWORD=votre-password
```

### Revenir en mode DEV
```bash
export MAIL_ENABLED=false
# ou simplement supprimer la variable
unset MAIL_ENABLED
```

## ⚠️ Sécurité

**Ne jamais commiter les credentials SMTP dans le code !**

✅ **BON** : Utiliser des variables d'environnement
```bash
export MAIL_PASSWORD=secret123
```

❌ **MAUVAIS** : Hard-coder dans application.yml
```yaml
spring.mail.password: secret123  # NE JAMAIS FAIRE ÇA !
```

## 📊 Monitoring

En production, surveillez :
- Les logs d'envoi d'emails (succès/échec)
- Le taux de delivery
- Les bounces et rejets
- Les quotas SMTP (certains providers limitent les envois)

---

**Dernière mise à jour :** 13 février 2026
