import { Routes } from '@angular/router';

import { UserRouteAccessService } from 'app/core/auth/user-route-access.service';
import { ASC } from 'app/config/navigation.constants';
import FactureResolve from './route/facture-routing-resolve.service';
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AccountService } from 'app/core/auth/account.service';
import { map } from 'rxjs/operators';

/** Saisie et modification manuelles réservées à la Direction (les autres utilisent « Générer »). */
const directionSeule: CanActivateFn = () => {
  const accountService = inject(AccountService);
  const router = inject(Router);
  return accountService.identity().pipe(map(() => accountService.estDirection() || router.parseUrl('/facture')));
};

const factureRoute: Routes = [
  {
    path: 'monitoring',
    loadComponent: () => import('./monitoring/facture-monitoring.component').then(m => m.FactureMonitoringComponent),
    canActivate: [UserRouteAccessService],
  },
  {
    path: '',
    loadComponent: () => import('./list/facture.component').then(m => m.FactureComponent),
    data: {
      defaultSort: `id,${ASC}`,
    },
    canActivate: [UserRouteAccessService],
  },
  {
    path: ':id/view',
    loadComponent: () => import('./detail/facture-detail.component').then(m => m.FactureDetailComponent),
    resolve: {
      facture: FactureResolve,
    },
    canActivate: [UserRouteAccessService],
  },
  {
    path: 'new',
    loadComponent: () => import('./update/facture-update.component').then(m => m.FactureUpdateComponent),
    resolve: {
      facture: FactureResolve,
    },
    canActivate: [UserRouteAccessService, directionSeule],
  },
  {
    path: ':id/edit',
    loadComponent: () => import('./update/facture-update.component').then(m => m.FactureUpdateComponent),
    resolve: {
      facture: FactureResolve,
    },
    canActivate: [UserRouteAccessService, directionSeule],
  },
];

export default factureRoute;
