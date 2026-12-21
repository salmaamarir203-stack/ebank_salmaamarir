import { Injectable } from '@angular/core';
import Keycloak from 'keycloak-js';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private kc = new Keycloak({
    url: 'http://localhost:8080',
    realm: 'ebank',
    clientId: 'angular-front'
  });

  async init(): Promise<void> {
    await this.kc.init({
      onLoad: 'login-required',
      pkceMethod: 'S256',
      checkLoginIframe: false
    });
  }

  get username(): string {
    return this.kc.tokenParsed?.['preferred_username'] ?? '';
  }

  get roles(): string[] {
    return this.kc.tokenParsed?.realm_access?.roles ?? [];
  }

  hasRole(role: string): boolean {
    return this.roles.includes(role);
  }

  async getValidToken(): Promise<string | undefined> {
    try {
      await this.kc.updateToken(30);
    } catch {
      this.kc.login();
    }
    return this.kc.token;
  }

  logout(): void {
    this.kc.logout({ redirectUri: window.location.origin });
  }
}