import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';

@Component({
  imports: [ReactiveFormsModule, RouterLink],
  selector: 'orbit-signin-page',
  styleUrl: './signin-page.css',
  templateUrl: './signin-page.html',
})
export class SigninPage {
  private readonly formBuilder = inject(FormBuilder);
  protected readonly notice = signal('');

  protected readonly form = this.formBuilder.nonNullable.group({
    identifier: ['', Validators.required],
    password: ['', Validators.required],
  });

  protected submit(): void {
    this.notice.set('');
    this.form.markAllAsTouched();
    if (this.form.invalid) return;

    this.notice.set('Sign-in is not connected yet. Your details have not been sent or checked.');
  }
}
