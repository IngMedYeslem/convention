import { Routes } from '@angular/router';

import { UserRouteAccessService } from 'app/core/auth/user-route-access.service';
import { ASC } from 'app/config/navigation.constants';
import ConventionResolve from './route/convention-routing-resolve.service';
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AccountService } from 'app/core/auth/account.service';
import { map } from 'rxjs/operators';

/** Création et modification réservées au niveau Service (séparation des tâches). */
const serviceSeul: CanActivateFn = () => {
  const accountService = inject(AccountService);
  const router = inject(Router);
  return accountService.identity().pipe(map(() => accountService.estService() || router.parseUrl('/convention')));
};

const conventionRoute: Routes = [
  {
    path: '',
    loadComponent: () => import('./list/convention.component').then(m => m.ConventionComponent),
    data: {
      defaultSort: `id,${ASC}`,
    },
    canActivate: [UserRouteAccessService],
  },
  {
    path: ':id/view',
    loadComponent: () => import('./detail/convention-detail.component').then(m => m.ConventionDetailComponent),
    resolve: {
      convention: ConventionResolve,
    },
    canActivate: [UserRouteAccessService],
  },
  {
    path: 'new',
    loadComponent: () => import('./update/convention-update.component').then(m => m.ConventionUpdateComponent),
    resolve: {
      convention: ConventionResolve,
    },
    canActivate: [UserRouteAccessService, serviceSeul],
  },
  {
    path: ':id/edit',
    loadComponent: () => import('./update/convention-update.component').then(m => m.ConventionUpdateComponent),
    resolve: {
      convention: ConventionResolve,
    },
    canActivate: [UserRouteAccessService, serviceSeul],
  },
];

export default conventionRoute;
