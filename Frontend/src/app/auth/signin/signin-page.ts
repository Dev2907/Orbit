import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthStateService } from '../auth-state.service';

@Component({
    imports: [ReactiveFormsModule, RouterLink],
    selector: 'orbit-signin-page',
    styleUrl: './signin-page.css',
    templateUrl: './signin-page.html',
})
export class SigninPage {
    private readonly formBuilder = inject(FormBuilder);
    private readonly authState = inject(AuthStateService);
    private readonly activatedRoute = inject(ActivatedRoute);
    private readonly router = inject(Router);
    protected readonly notice = signal('');
    protected readonly submitting = signal(false);

    protected readonly form = this.formBuilder.nonNullable.group({
        identifier: ['', Validators.required],
        password: ['', Validators.required],
    });

    protected submit(): void {
        this.notice.set('');
        this.form.markAllAsTouched();
        if (this.form.invalid) return;

        const { identifier, password } = this.form.getRawValue();
        this.submitting.set(true);
        this.authState.login({ identifier: identifier.trim(), password }).subscribe({
            next: () => {
                this.submitting.set(false);
                const requestedUrl = this.activatedRoute.snapshot.queryParamMap.get('returnUrl');
                const destination =
                    requestedUrl?.startsWith('/') && !requestedUrl.startsWith('//')
                        ? requestedUrl
                        : '/calendar';
                void this.router.navigateByUrl(destination);
            },
            error: (error: unknown) => {
                this.submitting.set(false);
                if (error instanceof HttpErrorResponse && error.status === 401) {
                    this.notice.set('The email/username or password is incorrect.');
                } else if (error instanceof HttpErrorResponse && error.status === 0) {
                    this.notice.set(
                        'Could not reach the server. Check your connection and try again.',
                    );
                } else {
                    this.notice.set('Sign-in could not be completed. Please try again.');
                }
            },
        });
    }
}
