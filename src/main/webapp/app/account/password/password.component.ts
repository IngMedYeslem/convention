import { Component, Injector, OnInit, Signal, inject, signal } from '@angular/core';
import { FormControl, FormGroup, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { toSignal } from '@angular/core/rxjs-interop';

import SharedModule from 'app/shared/shared.module';
import { AccountService } from 'app/core/auth/account.service';
import { Account } from 'app/core/auth/account.model';
import { PasswordService } from './password.service';
import PasswordStrengthBarComponent from './password-strength-bar/password-strength-bar.component';

@Component({
  selector: 'jhi-password',
  imports: [SharedModule, FormsModule, ReactiveFormsModule, PasswordStrengthBarComponent],
  templateUrl: './password.component.html',
})
export default class PasswordComponent implements OnInit {
  doNotMatch = signal(false);
  error = signal(false);
  erreurServeur = signal<string | null>(null);
  success = signal(false);
  account?: Signal<Account | undefined | null>;
  passwordForm = new FormGroup({
    currentPassword: new FormControl('', { nonNullable: true, validators: Validators.required }),
    newPassword: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(10), Validators.maxLength(100)],
    }),
    confirmPassword: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(10), Validators.maxLength(100)],
    }),
  });

  private readonly passwordService = inject(PasswordService);
  private readonly accountService = inject(AccountService);
  private readonly injector = inject(Injector);

  ngOnInit(): void {
    const account$ = this.accountService.identity();
    this.account = toSignal(account$, { injector: this.injector });
  }

  changePassword(): void {
    this.error.set(false);
    this.erreurServeur.set(null);
    this.success.set(false);
    this.doNotMatch.set(false);

    const { newPassword, confirmPassword, currentPassword } = this.passwordForm.getRawValue();
    if (newPassword !== confirmPassword) {
      this.doNotMatch.set(true);
    } else {
      this.passwordService.save(newPassword, currentPassword).subscribe({
        next: () => {
          this.success.set(true);
          // recharge le compte : le mot de passe n'est plus provisoire
          this.accountService.identity(true).subscribe();
        },
        error: err => {
          this.error.set(true);
          const cle = err?.error?.message as string | undefined;
          this.erreurServeur.set(cle?.startsWith('error.') ? cle : null);
        },
      });
    }
  }
}
