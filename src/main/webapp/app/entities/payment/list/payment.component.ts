import { AccountService } from 'app/core/auth/account.service';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { Component, OnInit, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

@Component({
  selector: 'jhi-payment',
  templateUrl: './payment.component.html',
  imports: [CommonModule, FontAwesomeModule, TranslateModule],
})
export class PaymentComponent implements OnInit {
  protected readonly compte = inject(AccountService);
  payments: any[] = [];

  private readonly translateSvc = inject(TranslateService);

  constructor(
    private http: HttpClient,
    private router: Router,
  ) {}

  ngOnInit(): void {
    this.loadPayments();
  }

  loadPayments(): void {
    this.http.get<any[]>('/api/payments').subscribe(data => {
      this.payments = data;
    });
  }

  createPayment(): void {
    this.router.navigate(['/payment/new']);
  }

  viewPayment(id: number): void {
    this.router.navigate(['/payment', id, 'view']);
  }

  editPayment(id: number): void {
    this.router.navigate(['/payment', id, 'edit']);
  }

  deletePayment(id: number): void {
    if (confirm(this.translateSvc.instant('messages.confirmSupprPaiement') as string)) {
      this.http.delete(`/api/payments/${id}`).subscribe(() => {
        this.loadPayments();
      });
    }
  }
}
