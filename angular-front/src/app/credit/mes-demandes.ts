import { Component, inject, signal, OnInit } from '@angular/core';
import { DatePipe } from '@angular/common';
import { CreditService, Demande } from './credit.service';

@Component({
  selector: 'app-mes-demandes',
  imports: [DatePipe],
  template: `
    <div class="container mt-4">
      <h3>Mes demandes de crédit</h3>
      @if (erreur()) {
        <div class="alert alert-danger">{{ erreur() }}</div>
      }
      <table class="table table-striped">
        <thead>
          <tr>
            <th>Référence</th><th>Montant</th><th>Durée</th>
            <th>Canal</th><th>Statut</th><th>Motif</th><th>Date</th>
          </tr>
        </thead>
        <tbody>
          @for (d of demandes(); track d.id) {
            <tr>
              <td>{{ d.reference }}</td>
              <td>{{ d.montant }}</td>
              <td>{{ d.dureeMois }} mois</td>
              <td>{{ d.canal }}</td>
              <td>{{ d.statut }}</td>
              <td>{{ d.motifDecision }}</td>
              <td>{{ d.dateDepot | date:'dd/MM/yyyy HH:mm' }}</td>
            </tr>
          } @empty {
            <tr><td colspan="7">Aucune demande.</td></tr>
          }
        </tbody>
      </table>
    </div>
  `
})
export class MesDemandes implements OnInit {
  private service = inject(CreditService);
  demandes = signal<Demande[]>([]);
  erreur = signal('');

  ngOnInit() {
    this.service.mesDemandes().subscribe({
      next: l => this.demandes.set(l),
      error: () => this.erreur.set('Impossible de charger tes demandes.')
    });
  }
}