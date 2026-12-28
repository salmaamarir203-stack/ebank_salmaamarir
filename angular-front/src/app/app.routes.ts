import { inject } from '@angular/core';
import { AuthService } from './auth/auth.service';
import { Routes } from '@angular/router';
import { roleGuard } from './auth/role.guard';

export const routes: Routes = [
  { path: 'accounts', canActivate: [roleGuard('CONSEILLER')], loadComponent: () => import('./accounts/accounts').then(m => m.Accounts) },
  { path: 'bot', canActivate: [roleGuard('CONSEILLER')], loadComponent: () => import('./bot/bot').then(m => m.Bot) },
  { path: 'credit/depot', canActivate: [roleGuard('CLIENT')],
    loadComponent: () => import('./credit/depot').then(m => m.Depot) },
  { path: 'credit/mes-demandes', canActivate: [roleGuard('CLIENT')],
    loadComponent: () => import('./credit/mes-demandes').then(m => m.MesDemandes) },
  { path: 'credit/conseiller', canActivate: [roleGuard('CONSEILLER')],
    loadComponent: () => import('./credit/conseiller').then(m => m.Conseiller) },
  { path: 'credit/telegram', canActivate: [roleGuard('CLIENT')], loadComponent: () => import('./credit/telegram').then(m => m.Telegram) },
  { path: 'credit/releves', canActivate: [roleGuard('CLIENT')],
    loadComponent: () => import('./credit/releves').then(m => m.Releves) },
  { path: 'dashboard', canActivate: [roleGuard('CONSEILLER')],
    loadComponent: () => import('./analytics/analytics').then(m => m.Analytics) },
  { path: '', pathMatch: 'full',
    redirectTo: () => inject(AuthService).hasRole('CONSEILLER') ? 'accounts' : 'credit/mes-demandes' }
];