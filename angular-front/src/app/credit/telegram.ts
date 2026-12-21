import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';

@Component({
  selector: 'app-telegram',
  template: `
    <div class="container mt-4" style="max-width: 500px">
      <h3>Lier mon compte Telegram</h3>
      <p>Génère un code, puis envoie au bot : <b>/lier CODE</b></p>
      <button class="btn btn-primary" (click)="generer()">Générer un code</button>
      @if (code()) {
        <div class="alert alert-success mt-3">
          Ton code : <b class="fs-4">{{ code() }}</b><br>
          Valable {{ validite() }}. Envoie <b>/lier {{ code() }}</b> au bot Telegram.
        </div>
      }
      @if (erreur()) {
        <div class="alert alert-danger mt-3">{{ erreur() }}</div>
      }
    </div>
  `
})
export class Telegram {
  private http = inject(HttpClient);
  code = signal('');
  validite = signal('');
  erreur = signal('');

  generer() {
    this.erreur.set('');
    this.http.post<{ code: string; validite: string }>(
      'http://localhost:9999/CREDIT/api/telegram/link-code', {}).subscribe({
      next: r => { this.code.set(r.code); this.validite.set(r.validite); },
      error: () => this.erreur.set('Impossible de générer le code.')
    });
  }
}