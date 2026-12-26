import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { ActivatedRoute, Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { TimelineComponent, TimeScaleComponent } from '../../../shared/components/timeline.component' ;
import { ColumnHeadComponent } from '../../../shared/components/column-head.component' ;
import { daysText } from '../../../shared/entities/day' ;
import { packName, packText, stockText } from '../../../shared/entities/form' ;
import { OrderKind } from '../../../shared/entities/meds' ;
import { moneyText, USUAL_DISCOUNT } from '../../../shared/entities/money' ;
import { KIND_LABELS, PlanStore, STATE_LABELS } from '../state/plan.store' ;

/** The next monthly order, or the early one, while its numbers can be changed. */
@Component( {
  selector: 'plan-page',
  imports: [ AlertsDisplayComponent, ColumnHeadComponent, ConfirmDialogComponent, DatePipe, PageTitleComponent,
             PageToolbarComponent, RouterLink, TimelineComponent, TimeScaleComponent,
             ToolbarActionComponent ],
  templateUrl: './plan-page.component.html',
  styleUrl: './order.css'
} )
export class PlanPageComponent implements OnInit {

  protected store = inject( PlanStore ) ;
  private router = inject( Router ) ;

  protected kind:OrderKind = inject( ActivatedRoute ).snapshot.data[ 'kind' ] ;
  protected isPlacing = signal( false ) ;
  protected isCopied = signal( false ) ;
  // For browsers that don't let a page copy, as over plain HTTP
  protected isListShown = signal( false ) ;

  protected readonly daysText = daysText ;
  protected readonly moneyText = moneyText ;
  protected readonly usualDiscount = USUAL_DISCOUNT ;
  protected readonly packName = packName ;
  protected readonly packText = packText ;
  protected readonly stockText = stockText ;
  protected readonly kindLabels = KIND_LABELS ;
  protected readonly stateLabels = STATE_LABELS ;

  ngOnInit() {
    // The store outlives the page, and each visit begins with all medicines
    this.store.isOnlyToBuy.set( false ) ;
    this.store.load( this.kind ) ;
  }

  protected async copy() {
    try {
      await navigator.clipboard.writeText( this.store.list() ) ;
      this.isCopied.set( true ) ;
      setTimeout( () => this.isCopied.set( false ), 2000 ) ;
    }
    catch {
      this.isListShown.set( true ) ;
    }
  }

  protected async place() {
    this.isPlacing.set( false ) ;
    const order = await this.store.place() ;
    if( order ) {
      this.router.navigate( [ '/order', order.id ] ) ;
    }
  }

  protected isChecked( event:Event ):boolean {
    return ( event.target as HTMLInputElement ).checked ;
  }

  protected numberOf( event:Event ):number {
    return +( event.target as HTMLInputElement ).value ;
  }
}
