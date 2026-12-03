import { AccountService } from 'app/core/auth/account.service';
import { translateServerError } from 'app/core/util/server-error';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { CommonModule } from '@angular/common';
import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

@Component({
  selector: 'jhi-payment-detail',
  templateUrl: './payment-detail.component.html',
  imports: [CommonModule, FontAwesomeModule, TranslateModule],
})
export class PaymentDetailComponent implements OnInit {
  protected readonly compte = inject(AccountService);
  payment: any = null;
  paymentId: number;

  private readonly translateSvc = inject(TranslateService);

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private http: HttpClient,
  ) {
    this.paymentId = Number(this.route.snapshot.paramMap.get('id'));
  }

  ngOnInit(): void {
    this.loadPayment();
  }

  loadPayment(): void {
    this.http.get(`/api/payments/${this.paymentId}`).subscribe({
      next: data => {
        this.payment = data;
      },
      error: error => {
        console.error('Erreur chargement paiement:', error);
        this.router.navigate(['/payment']);
      },
    });
  }

  edit(): void {
    this.router.navigate(['/payment', this.paymentId, 'edit']);
  }

  delete(): void {
    if (confirm(this.translateSvc.instant('messages.confirmSupprPaiement') as string)) {
      this.http.delete(`/api/payments/${this.paymentId}`).subscribe({
        next: () => {
          this.showSuccessNotification('Paiement supprimé avec succès');
          this.router.navigate(['/payment']);
        },
        error: error => {
          console.error('Erreur suppression:', error);
          alert(translateServerError(this.translateSvc, error, 'messages.erreurSuppression'));
        },
      });
    }
  }

  previousState(): void {
    this.router.navigate(['/payment']);
  }

  private showSuccessNotification(message: string): void {
    const notification = document.createElement('div');
    notification.className = 'alert alert-success alert-dismissible fade show position-fixed';
    notification.style.cssText = 'top: 20px; right: 20px; z-index: 9999; min-width: 300px;';
    notification.innerHTML = `
      <strong>Succès!</strong> ${message}
      <button type="button" class="btn-close" onclick="this.parentElement.remove()"></button>
    `;
    document.body.appendChild(notification);

    setTimeout(() => {
      if (notification.parentElement) {
        notification.remove();
      }
    }, 3000);
  }
}
