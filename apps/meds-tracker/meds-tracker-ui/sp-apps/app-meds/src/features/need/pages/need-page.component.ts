import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent } from '@aster/client-core' ;
import { ColumnHeadComponent } from '../../../shared/components/column-head.component' ;
import { amountText, packText } from '../../../shared/entities/form' ;
import { moneyText } from '../../../shared/entities/money' ;
import { NeedStore, packsText } from '../state/need.store' ;

/** What a month takes and costs with the doses of today. */
@Component( {
  selector: 'need-page',
  imports: [ AlertsDisplayComponent, ColumnHeadComponent, PageTitleComponent, RouterLink ],
  templateUrl: './need-page.component.html',
  styleUrl: './need-page.component.css'
} )
export class NeedPageComponent implements OnInit {

  protected store = inject( NeedStore ) ;

  protected readonly amountText = amountText ;
  protected readonly moneyText = moneyText ;
  protected readonly packsText = packsText ;
  protected readonly packText = packText ;

  ngOnInit() {
    this.store.load() ;
  }
}
