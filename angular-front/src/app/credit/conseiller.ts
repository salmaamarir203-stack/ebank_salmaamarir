import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CreditService, Demande } from './credit.service';

@Component({
  selector: 'app-conseiller',
  imports: [FormsModule, DatePipe],
  template: `
    <h3>Tableau de bord conseiller</h3>

    <div class="row g-2 align-items-end mb-3">
      <div class="col-auto">
        <label class="form-label">Déposées du</label>
        <input class="form-control" type="date" [ngModel]="debut()" (ngModelChange)="debut.set($event)">
      </div>
      <div class="col-auto">
        <label class="form-label">au</label>
        <input class="form-control" type="date" [ngModel]="fin()" (ngModelChange)="fin.set($event)">
      </div>
      <div class="col-auto">
        <button class="btn btn-outline-secondary" (click)="debut.set(''); fin.set('')">Effacer</button>
      </div>
      <div class="col-auto">
        <button class="btn btn-outline-primary" (click)="charger()">Actualiser</button>
      </div>
    </div>

    <div class="row g-3 mb-4">
      <div class="col-md-3"><div class="card text-center"><div class="card-body">
        <div class="fs-2">{{ stats().attente }}</div><div>En attente</div></div></div></div>
      <div class="col-md-3"><div class="card text-center"><div class="card-body">
        <div class="fs-2">{{ stats().acceptees }}</div><div>Acceptées</div></div></div></div>
      <div class="col-md-3"><div class="card text-center"><div class="card-body">
        <div class="fs-2">{{ stats().refusees }}</div><div>Refusées</div></div></div></div>
      <div class="col-md-3"><div class="card text-center"><div class="card-body">
        <div class="fs-2">{{ stats().delai }}</div><div>Délai moyen de décision</div></div></div></div>
    </div>

    @if (erreur()) {
      <div class="alert alert-danger">{{ erreur() }}</div>
    }

    <table class="table table-striped align-middle">
      <thead>
        <tr>
          <th>Référence</th><th>Client</th><th>Montant</th><th>Durée</th>
          <th>Canal</th><th>Statut</th><th>Date</th><th>Décision</th>
        </tr>
      </thead>
      <tbody>
        @for (d of filtrees(); track d.id) {
          <tr>
            <td>{{ d.reference }}</td>
            <td>{{ d.customerId.substring(0, 8) }}…</td>
            <td>{{ d.montant }}</td>
            <td>{{ d.dureeMois }} mois</td>
            <td>{{ d.canal }}</td>
            <td>{{ d.statut }}</td>
            <td>{{ d.dateDepot | date:'dd/MM/yyyy HH:mm' }}</td>
            <td>
              @if (d.statut === 'EN_ATTENTE') {
                <input class="form-control form-control-sm mb-1" placeholder="Motif"
                       [(ngModel)]="motifs[d.reference]">
                <button class="btn btn-success btn-sm me-1" (click)="accepter(d)">Accepter</button>
                <button class="btn btn-danger btn-sm" (click)="refuser(d)">Refuser</button>
              } @else {
                {{ d.motifDecision }}
              }
            </td>
          </tr>
        } @empty {
          <tr><td colspan="8">Aucune demande.</td></tr>
        }
      </tbody>
    </table>
  `
})
export class Conseiller implements OnInit {
  private service = inject(CreditService);
  toutes = signal<Demande[]>([]);
  debut = signal('');
  fin = signal('');
  erreur = signal('');
  motifs: Record<string, string> = {};

  private toDate(s: string) { return new Date(s.substring(0, 23)); }

  filtrees = computed(() => {
    const d1 = this.debut() ? new Date(this.debut() + 'T00:00:00') : null;
    const d2 = this.fin() ? new Date(this.fin() + 'T23:59:59') : null;
    return this.toutes().filter(d => {
      const t = this.toDate(d.dateDepot);
      return (!d1 || t >= d1) && (!d2 || t <= d2);
    });
  });

  stats = computed(() => {
    const l = this.filtrees();
    const attente = l.filter(d => d.statut === 'EN_ATTENTE').length;
    const refusees = l.filter(d => d.statut === 'REFUSEE').length;
    const traitees = l.filter(d => d.statut !== 'EN_ATTENTE' && d.dateDecision);
    const acceptees = l.length - attente - refusees;
    let delai = '-';
    if (traitees.length > 0) {
      const ms = traitees.reduce((s, d) =>
        s + (this.toDate(d.dateDecision!).getTime() - this.toDate(d.dateDepot).getTime()), 0) / traitees.length;
      const min = ms / 60000;
      delai = min < 60 ? min.toFixed(1) + ' min' : (min / 60).toFixed(1) + ' h';
    }
    return { attente, acceptees, refusees, delai };
  });

  ngOnInit() { this.charger(); }

  charger() {
    this.service.toutes().subscribe({
      next: l => { this.toutes.set(l); this.erreur.set(''); },
      error: () => this.erreur.set('Impossible de charger les demandes.')
    });
  }

  accepter(d: Demande) {
    this.service.accepter(d.reference, this.motifs[d.reference] ?? '').subscribe({
      next: () => this.charger(),
      error: () => this.erreur.set('Acceptation impossible.')
    });
  }

  refuser(d: Demande) {
    const motif = (this.motifs[d.reference] ?? '').trim();
    if (!motif) { this.erreur.set('Le motif est obligatoire pour refuser.'); return; }
    this.service.refuser(d.reference, motif).subscribe({
      next: () => this.charger(),
      error: () => this.erreur.set('Refus impossible.')
    });
  }
}