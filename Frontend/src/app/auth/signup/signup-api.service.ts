import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface SignupRequest {
    email: string;
    username: string;
    password: string;
    acceptedTerms: boolean;
}

export interface SignupResponse {
    id: string;
    email: string;
    username: string;
    createdAt: string;
}

export interface ApiErrorResponse {
    code: string;
    message: string;
    fieldErrors: Record<string, string>;
}

@Injectable({ providedIn: 'root' })
export class SignupApiService {
    private readonly http = inject(HttpClient);

    signup(request: SignupRequest): Observable<SignupResponse> {
        return this.http.post<SignupResponse>('/api/auth/signup', request);
    }
}

export function getApiErrorResponse(error: unknown): ApiErrorResponse | null {
    if (
        !(error instanceof HttpErrorResponse) ||
        typeof error.error !== 'object' ||
        error.error === null
    ) {
        return null;
    }

    const body = error.error as Partial<ApiErrorResponse>;
    if (typeof body.message !== 'string') return null;

    return {
        code: typeof body.code === 'string' ? body.code : 'REQUEST_FAILED',
        message: body.message,
        fieldErrors:
            typeof body.fieldErrors === 'object' && body.fieldErrors !== null
                ? body.fieldErrors
                : {},
    };
}
