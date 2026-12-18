import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface AuthenticatedUser {
    id: string;
    email: string;
    username: string;
}

export interface AuthTokenResponse {
    accessToken: string;
    tokenType: string;
    expiresInSeconds: number;
    user: AuthenticatedUser;
}

export interface LoginRequest {
    identifier: string;
    password: string;
}

@Injectable({ providedIn: 'root' })
export class AuthApiService {
    private readonly http = inject(HttpClient);

    login(request: LoginRequest): Observable<AuthTokenResponse> {
        return this.http.post<AuthTokenResponse>('/api/auth/login', request, {
            withCredentials: true,
        });
    }

    refresh(): Observable<AuthTokenResponse> {
        return this.http.post<AuthTokenResponse>(
            '/api/auth/refresh',
            {},
            { withCredentials: true },
        );
    }

}
