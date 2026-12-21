import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CreditService, Demande } from './credit.service';

@Component({
  selector: 'app-depot',
  imports: [FormsModule, RouterLink],
  template: `
    <div class="container mt-4" style="max-width: 500px">
      <h3>Déposer une demande de crédit</h3>

      @if (!resultat()) {
        <div class="mb-3">
          <label class="form-label">Montant (MAD)</label>
          <input class="form-control" type="number" [(ngModel)]="montant" [disabled]="confirmation()">
        </div>
        <div class="mb-3">
          <label class="form-label">Durée (mois)</label>
          <input class="form-control" type="number" [(ngModel)]="duree" [disabled]="confirmation()">
        </div>

        @if (!confirmation()) {
          <button class="btn btn-primary" (click)="recap()">Continuer</button>
        } @else {
          <div class="alert alert-info">
            Récapitulatif : <b>{{ montant }} MAD</b> sur <b>{{ duree }} mois</b>.
          </div>
          <button class="btn btn-success me-2" (click)="confirmer()">Confirmer le dépôt</button>
          <button class="btn btn-secondary" (click)="confirmation.set(false)">Modifier</button>
        }
      } @else {
        <div class="alert alert-success">
          Demande enregistrée. Référence : <b>{{ resultat()!.reference }}</b>
          (statut : {{ resultat()!.statut }})
        </div>
        <a class="btn btn-primary" routerLink="/credit/mes-demandes">Voir mes demandes</a>
      }

      @if (erreur()) {
        <div class="alert alert-danger mt-3">{{ erreur() }}</div>
      }
    </div>
  `
})
export class Depot {
  private service = inject(CreditService);
  montant = 20000;
  duree = 12;
  confirmation = signal(false);
  resultat = signal<Demande | null>(null);
  erreur = signal('');

  recap() {
    this.erreur.set('');
    if (this.montant <= 0 || this.duree <= 0) {
      this.erreur.set('Montant et durée doivent être positifs.');
      return;
    }
    this.confirmation.set(true);
  }

  confirmer() {
    this.service.deposer(this.montant, this.duree).subscribe({
      next: d => this.resultat.set(d),
      error: () => this.erreur.set('Le dépôt a échoué. Réessaie plus tard.')
    });
  }
}