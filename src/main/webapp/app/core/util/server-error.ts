import { HttpErrorResponse } from '@angular/common/http';
import { TranslateService } from '@ngx-translate/core';

/**
 * Message d'erreur serveur dans la langue de l'interface.
 * Le serveur renvoie une clé (`message: "error.xxx"`) et des paramètres ; le texte du serveur
 * (en français) n'est utilisé qu'en dernier recours.
 */
export function translateServerError(translate: TranslateService, err: unknown, fallbackKey = 'error.http.500'): string {
  const body = err instanceof HttpErrorResponse ? (err.error as { message?: string; params?: unknown; title?: string } | null) : null;
  const key = body?.message;
  if (key && typeof key === 'string' && key.startsWith('error.')) {
    const params = body.params && typeof body.params === 'object' ? (body.params as Record<string, unknown>) : undefined;
    const text = translate.instant(key, params) as string;
    if (text !== key && !text.startsWith('translation-not-found')) {
      return text;
    }
  }
  return translate.instant(fallbackKey) as string;
}
