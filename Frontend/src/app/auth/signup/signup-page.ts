import { Component, inject, signal } from '@angular/core';
import {
    AbstractControl,
    FormBuilder,
    ReactiveFormsModule,
    ValidationErrors,
    ValidatorFn,
    Validators,
} from '@angular/forms';
import { RouterLink } from '@angular/router';
import { getApiErrorResponse, SignupApiService } from './signup-api.service';

type SignupField = 'email' | 'username' | 'password' | 'acceptedTerms';

const passwordsMatch: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
    const password = control.get('password')?.value;
    const confirmation = control.get('confirmPassword')?.value;
    return !confirmation || password === confirmation ? null : { passwordsDoNotMatch: true };
};

@Component({
    imports: [ReactiveFormsModule, RouterLink],
    selector: 'orbit-signup-page',
    styleUrl: './signup-page.css',
    templateUrl: './signup-page.html',
})
export class SignupPage {
    private readonly formBuilder = inject(FormBuilder);
    private readonly signupApi = inject(SignupApiService);
    protected readonly notice = signal('');
    protected readonly noticeIsSuccess = signal(false);
    protected readonly submitting = signal(false);
    protected readonly serverFieldErrors = signal<Partial<Record<SignupField, string>>>({});

    protected readonly form = this.formBuilder.nonNullable.group(
        {
            email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
            username: [
                '',
                [
                    Validators.required,
                    Validators.minLength(3),
                    Validators.maxLength(30),
                    Validators.pattern(/^[A-Za-z0-9_]+$/),
                ],
            ],
            password: [
                '',
                [Validators.required, Validators.minLength(12), Validators.maxLength(128)],
            ],
            confirmPassword: ['', Validators.required],
            acceptedTerms: [false, Validators.requiredTrue],
        },
        { validators: passwordsMatch },
    );

    protected submit(): void {
        this.notice.set('');
        this.noticeIsSuccess.set(false);
        this.serverFieldErrors.set({});
        this.form.markAllAsTouched();
        if (this.form.invalid) return;

        const { email, username, password, acceptedTerms } = this.form.getRawValue();
        this.submitting.set(true);

        this.signupApi.signup({ email, username, password, acceptedTerms }).subscribe({
            next: (response) => {
                this.submitting.set(false);
                this.noticeIsSuccess.set(true);
                this.notice.set(`Account created for @${response.username}`);
                this.form.reset();
            },
            error: (error: unknown) => {
                this.submitting.set(false);
                const apiError = getApiErrorResponse(error);
                if (apiError) {
                    this.serverFieldErrors.set({
                        email: apiError.fieldErrors['email'],
                        username: apiError.fieldErrors['username'],
                        password: apiError.fieldErrors['password'],
                        acceptedTerms: apiError.fieldErrors['acceptedTerms'],
                    });
                    this.notice.set(apiError.message);
                } else {
                    this.notice.set(
                        'Could not reach the server. Check your connection and try again.',
                    );
                }
            },
        });
    }

    protected clearServerFieldError(field: SignupField): void {
        this.serverFieldErrors.update((errors) => ({ ...errors, [field]: undefined }));
    }
}
