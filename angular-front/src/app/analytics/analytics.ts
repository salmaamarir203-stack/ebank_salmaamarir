import { Component, inject, signal, OnInit, OnDestroy } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';

interface Row {
  accountId: string;
  windowStart: string;
  windowEnd: string;
  count: number;
  totalDebit: number;
  totalCredit: number;
}
interface Stats {
  totals: { count: number; totalDebit: number; totalCredit: number };
  rows: Row[];
}

@Component({
  selector: 'app-analytics',
  imports: [DatePipe, DecimalPipe],
  template: `
    <div class="container mt-4">
      <div class="d-flex justify-content-between align-items-center mb-3">
        <h3 class="mb-0">Operations bancaires en temps reel</h3>
        <button class="btn btn-outline-primary btn-sm" (click)="generer()">Generer 10 operations</button>
      </div>
      @if (erreur()) {
        <div class="alert alert-danger">{{ erreur() }}</div>
      }
      <div class="row g-3 mb-4">
        <div class="col-md-4"><div class="card text-center"><div class="card-body">
          <div class="text-muted">Operations</div>
          <div class="fs-3">{{ stats().totals.count }}</div></div></div></div>
        <div class="col-md-4"><div class="card text-center"><div class="card-body">
          <div class="text-muted">Total debits</div>
          <div class="fs-3 text-danger">{{ stats().totals.totalDebit | number:'1.0-2' }}</div></div></div></div>
        <div class="col-md-4"><div class="card text-center"><div class="card-body">
          <div class="text-muted">Total credits</div>
          <div class="fs-3 text-success">{{ stats().totals.totalCredit | number:'1.0-2' }}</div></div></div></div>
      </div>
      <div class="alert alert-info">
        Crédits reçus via Kafka : {{ credits().total }} |
        En attente : {{ credits().enAttente }} |
        Acceptés : {{ credits().acceptees }} |
        Refusés : {{ credits().refusees }} |
        Montant total : {{ credits().montantTotal | number:'1.0-2' }}
      </div>
      <div class="text-muted small mb-2">
        Actualisation automatique toutes les 3 s
        @if (maj()) { - derniere mise a jour {{ maj() | date:'HH:mm:ss' }} }
      </div>
      <table class="table table-striped">
        <thead>
          <tr><th>Compte</th><th>Periode (1 min)</th><th>Operations</th><th>Debits</th><th>Credits</th></tr>
        </thead>
        <tbody>
          @for (r of stats().rows; track r.accountId + r.windowStart) {
            <tr>
              <td>{{ r.accountId.substring(0, 8) }}...</td>
              <td>{{ r.windowStart | date:'HH:mm' }} - {{ r.windowEnd | date:'HH:mm' }}</td>
              <td>{{ r.count }}</td>
              <td>{{ r.totalDebit | number:'1.0-2' }}</td>
              <td>{{ r.totalCredit | number:'1.0-2' }}</td>
            </tr>
          } @empty {
            <tr><td colspan="5">Aucune operation pour le moment.</td></tr>
          }
        </tbody>
      </table>
    </div>
  `
})
export class Analytics implements OnInit, OnDestroy {
  private http = inject(HttpClient);
  stats = signal<Stats>({ totals: { count: 0, totalDebit: 0, totalCredit: 0 }, rows: [] });
  erreur = signal('');
  credits = signal({ total: 0, enAttente: 0, acceptees: 0, refusees: 0, montantTotal: 0 });
  maj = signal<Date | null>(null);
  private timer?: ReturnType<typeof setInterval>;

  ngOnInit() {
    this.charger();
    this.timer = setInterval(() => this.charger(), 3000);
  }

  ngOnDestroy() {
    if (this.timer) clearInterval(this.timer);
  }

  private charger() {
    this.http.get<{ total: number; enAttente: number; acceptees: number; refusees: number; montantTotal: number }>(
      'http://localhost:9999/ANALYTICS-SERVICE/api/analytics/credits')
      .subscribe({ next: c => this.credits.set(c), error: () => this.erreur.set('Statistiques indisponibles.') });
    this.http.get<Stats>('http://localhost:9999/ANALYTICS-SERVICE/api/analytics/stats').subscribe({
      next: s => { this.stats.set(s); this.maj.set(new Date()); this.erreur.set(''); },
      error: () => this.erreur.set('Statistiques indisponibles.')
    });
  }

  generer() {
    this.http.post('http://localhost:9999/EBANK-SERVICE/operations/simulate?count=10', {}).subscribe({
      next: () => this.charger(),
      error: () => this.erreur.set('Generation impossible.')
    });
  }
}