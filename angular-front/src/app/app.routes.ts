import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: 'accounts', loadComponent: () => import('./accounts/accounts').then(m => m.Accounts) },
  { path: 'bot', loadComponent: () => import('./bot/bot').then(m => m.Bot) },
  { path: '', redirectTo: 'accounts', pathMatch: 'full' }
];
