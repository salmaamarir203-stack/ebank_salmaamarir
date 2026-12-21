import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';

const API = 'http://localhost:9999/CREDIT/api/credits';

export interface Demande {
  id: number;
  reference: string;
  customerId: string;
  montant: number;
  dureeMois: number;
  canal: string;
  statut: string;
  motifDecision?: string;
  conseillerId?: string;
  dateDepot: string;
  dateDecision?: string;
}

@Injectable({ providedIn: 'root' })
export class CreditService {
  private http = inject(HttpClient);

  deposer(montant: number, dureeMois: number) {
    return this.http.post<Demande>(API, { montant, dureeMois, canal: 'ANGULAR' });
  }

  mesDemandes() {
    return this.http.get<Demande[]>(API + '/mine');
  }

  toutes() {
    return this.http.get<Demande[]>(API);
  }

  accepter(reference: string, motif: string) {
    return this.http.put<Demande>(`${API}/${reference}/accept`, { motif });
  }

  refuser(reference: string, motif: string) {
    return this.http.put<Demande>(`${API}/${reference}/reject`, { motif });
  }
}