import { TranslateService } from '@ngx-translate/core';
import { Component, OnInit, inject } from '@angular/core';
import { RouterModule } from '@angular/router';
import { NgbModal } from '@ng-bootstrap/ng-bootstrap';
import SharedModule from 'app/shared/shared.module';
import { IUniteOrganisationnelle } from '../unite-organisationnelle.model';
import { UniteOrganisationnelleService } from '../service/unite-organisationnelle.service';

@Component({
  selector: 'jhi-unite-organisationnelle',
  templateUrl: './unite-organisationnelle.component.html',
  imports: [RouterModule, SharedModule],
})
export class UniteOrganisationnelleComponent implements OnInit {
  unites: IUniteOrganisationnelle[] = [];
  isLoading = false;

  private service = inject(UniteOrganisationnelleService);
  private modalService = inject(NgbModal);

  private readonly translateSvc = inject(TranslateService);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.isLoading = true;
    this.service.findAll().subscribe({
      next: data => {
        this.unites = data;
        this.isLoading = false;
      },
      error: () => {
        this.isLoading = false;
      },
    });
  }

  delete(unite: IUniteOrganisationnelle): void {
    if (confirm(this.translateSvc.instant('messages.confirmSupprUnite', { nom: unite.nom }) as string)) {
      this.service.delete(unite.id).subscribe(() => this.load());
    }
  }
}
