import { Injectable, signal } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class LoadingService {
  readonly isLoading = signal(false);

  setLoading(value: boolean): void {
    this.isLoading.set(value);
  }
}
