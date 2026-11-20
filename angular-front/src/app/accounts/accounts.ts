import { AsyncPipe, CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { catchError, map, Observable, of } from 'rxjs';

interface Account {
  id: string;
  balance: number;
  createdAt: string;
  type: string;
  customerId: number;
}

enum RequestStatus {
  SUCCESS,
  ERROR
}

interface AccountListState {
  accounts: Account[];
  status: RequestStatus;
  errorMessage?: string;
}

@Component({
  selector: 'app-accounts',
  imports: [AsyncPipe, CommonModule],
  templateUrl: './accounts.html'
})
export class Accounts {
  private readonly http = inject(HttpClient);
  readonly SUCCESS = RequestStatus.SUCCESS;
  readonly state$: Observable<AccountListState> = this.http
    .get<Account[]>('http://localhost:9999/EBANK-SERVICE/accounts')
    .pipe(
      map(accounts => ({ accounts, status: RequestStatus.SUCCESS })),
      catchError(error => of({
        accounts: [],
        status: RequestStatus.ERROR,
        errorMessage: error.statusText
      }))
    );
}
