import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';

const API = 'http://localhost:9999/RELEVES/api/releves';

interface Releve {
  id: number;
  accountId: string;
  mois: string;
  soldeOuverture: number;
  soldeCloture: number;
  totalDebit: number;
  totalCredit: number;
  lignes: { dateOperation: string; typeOperation: string; montant: number; soldeApres: number }[];
}

@Component({
  selector: 'app-releves',
  imports: [DatePipe, DecimalPipe],
  template: `
    <h3>Mes relevés</h3>
    @if (erreur()) { <div class="alert alert-danger">{{ erreur() }}</div> }
    @for (r of releves(); track r.id) {
      <div class="card mb-3"><div class="card-body">
        <h5>{{ r.mois }} - compte {{ r.accountId.substring(0, 8) }}…</h5>
        <p>Ouverture : {{ r.soldeOuverture | number:'1.2-2' }} | Débits : {{ r.totalDebit | number:'1.2-2' }} |
           Crédits : {{ r.totalCredit | number:'1.2-2' }} | Clôture : {{ r.soldeCloture | number:'1.2-2' }}</p>
        <table class="table table-sm">
          <thead><tr><th>Date</th><th>Type</th><th>Montant</th><th>Solde</th></tr></thead>
          <tbody>
            @for (l of r.lignes; track $index) {
              <tr><td>{{ l.dateOperation | date:'dd/MM/yyyy' }}</td><td>{{ l.typeOperation }}</td>
                  <td>{{ l.montant | number:'1.2-2' }}</td><td>{{ l.soldeApres | number:'1.2-2' }}</td></tr>
            }
          </tbody>
        </table>
        <button class="btn btn-outline-primary btn-sm" (click)="telecharger(r)">Télécharger (CSV)</button>
      </div></div>
    } @empty { <p>Aucun relevé.</p> }
  `
})
export class Releves implements OnInit {
  private http = inject(HttpClient);
  releves = signal<Releve[]>([]);
  erreur = signal('');

  ngOnInit() {
    this.http.get<Releve[]>(API + '/mine').subscribe({
      next: l => this.releves.set(l),
      error: () => this.erreur.set('Impossible de charger les relevés.')
    });
  }

  telecharger(r: Releve) {
    this.http.get(`${API}/${r.id}/csv`, { responseType: 'blob' }).subscribe({
      next: b => {
        const a = document.createElement('a');
        a.href = URL.createObjectURL(b);
        a.download = `releve-${r.mois}.csv`;
        a.click();
        URL.revokeObjectURL(a.href);
      },
      error: () => this.erreur.set('Téléchargement impossible.')
    });
  }
}
