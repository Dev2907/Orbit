import { Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';

const passwordsMatch: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const password = control.get('password')?.value;
  const confirmation = control.get('confirmPassword')?.value;
  return !confirmation || password === confirmation ? null : { passwordsDoNotMatch: true };
};

@Component({
  imports: [ReactiveFormsModule],
  selector: 'orbit-signup-page',
  styleUrl: './signup-page.css',
  templateUrl: './signup-page.html',
})
export class SignupPage {
  private readonly formBuilder = inject(FormBuilder);
  protected readonly notice = signal('');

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
      password: ['', Validators.required],
      confirmPassword: ['', Validators.required],
      acceptedTerms: [false, Validators.requiredTrue],
    },
    { validators: passwordsMatch },
  );

  protected submit(): void {
    this.notice.set('');
    this.form.markAllAsTouched();
    if (this.form.invalid) return;

    this.notice.set('Signup is not connected yet. Your details have not been sent or saved.');
  }
}
