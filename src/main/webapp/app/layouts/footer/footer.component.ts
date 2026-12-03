import { TranslateModule } from '@ngx-translate/core';
import { Component } from '@angular/core';

@Component({
  selector: 'jhi-footer',
  templateUrl: './footer.component.html',
  imports: [TranslateModule],
})
export default class FooterComponent {
  currentYear = new Date().getFullYear();
}
