import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent } from '@aster/client-core' ;
import { amountText, packName, packText } from '../../../shared/entities/form' ;
import { moneyText } from '../../../shared/entities/money' ;
import { NeedRow, NeedStore } from '../state/need.store' ;

/** What a month takes and costs with the doses of today. */
@Component( {
  selector: 'need-page',
  imports: [ AlertsDisplayComponent, PageTitleComponent, RouterLink ],
  templateUrl: './need-page.component.html',
  styleUrl: './need-page.component.css'
} )
export class NeedPageComponent implements OnInit {

  protected store = inject( NeedStore ) ;

  protected readonly amountText = amountText ;
  protected readonly moneyText = moneyText ;
  protected readonly packText = packText ;

  ngOnInit() {
    this.store.load() ;
  }

  /** Such as '4.3 strips'. */
  protected packsText( row:NeedRow ):string {
    const packs = Math.round( row.packs * 10 ) / 10 ;
    return packs === 0 ? 'under 0.1' : `${packs} ${packName( row.need.packType, packs )}` ;
  }
}
