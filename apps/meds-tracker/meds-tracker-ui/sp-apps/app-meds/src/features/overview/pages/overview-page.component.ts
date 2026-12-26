import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { daysText } from '../../../shared/entities/day' ;
import { amountText, packText } from '../../../shared/entities/form' ;
import { OverviewStore } from '../state/overview.store' ;

@Component( {
  selector: 'overview-page',
  imports: [ AlertsDisplayComponent, DatePipe, PageTitleComponent, PageToolbarComponent,
             RouterLink, ToolbarActionComponent ],
  templateUrl: './overview-page.component.html',
  styleUrl: './overview-page.component.css'
} )
export class OverviewPageComponent implements OnInit {

  protected store = inject( OverviewStore ) ;

  protected readonly amountText = amountText ;
  protected readonly packText = packText ;
  protected readonly daysText = daysText ;

  ngOnInit() {
    this.store.load() ;
  }
}
