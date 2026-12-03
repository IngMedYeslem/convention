import { Injectable } from '@angular/core';
import { HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';
import { Observable } from 'rxjs';

/**
 * Rend relatives les URL d'API écrites en absolu ("/api/...", "/management/...").
 *
 * En production l'application est déployée sous un contexte Tomcat (<base href="/conventionV1/">).
 * Une URL "/api/x" partirait vers la racine du serveur (404) ; "api/x" est résolue par le navigateur
 * par rapport à la <base href> : "/conventionV1/api/x" en prod, "/api/x" en dev (base "/").
 */
@Injectable()
export class ContextPathInterceptor implements HttpInterceptor {
  private static readonly ABSOLUTE_API = /^\/(api|management|v3\/api-docs)(\/|\?|$)/;

  intercept(request: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    if (ContextPathInterceptor.ABSOLUTE_API.test(request.url)) {
      request = request.clone({ url: request.url.substring(1) });
    }
    return next.handle(request);
  }
}
