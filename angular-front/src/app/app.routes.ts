import { Routes } from '@angular/router';
import { roleGuard } from './auth/role.guard';

export const routes: Routes = [
  { path: 'accounts', loadComponent: () => import('./accounts/accounts').then(m => m.Accounts) },
  { path: 'bot', loadComponent: () => import('./bot/bot').then(m => m.Bot) },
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
  { path: '', redirectTo: 'accounts', pathMatch: 'full' }
];