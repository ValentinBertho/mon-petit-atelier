import { version } from '../../../package.json';

/** Version de l'application, lue dans package.json au build. Envoyée à l'API pour le suivi des versions installées. */
export const APP_VERSION: string = version;
