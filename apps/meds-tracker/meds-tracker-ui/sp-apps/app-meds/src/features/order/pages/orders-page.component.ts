import { DatePipe } from '@angular/common' ;
import { Component, ElementRef, inject, OnInit, signal, viewChild } from '@angular/core' ;
import { takeUntilDestroyed } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, Router } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ColumnHeadComponent } from '../../../shared/components/column-head.component' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { packText } from '../../../shared/entities/form' ;
import { Order } from '../../../shared/entities/meds' ;
import { moneyText } from '../../../shared/entities/money' ;
import { costOfItem, OrdersStore, STATE_LABELS } from '../state/orders.store' ;

// Below it, the details are under the list. Also in orders-page.component.css
const ONE_PANE = '( max-width: 1150px )' ;

/** The orders that were placed on the left, and the details of one on the right. */
@Component( {
  selector: 'orders-page',
  imports: [ AlertsDisplayComponent, ColumnHeadComponent, ConfirmDialogComponent, DatePipe,
             PageTitleComponent, PageToolbarComponent, ToolbarActionComponent ],
  templateUrl: './orders-page.component.html',
  styleUrls: [ './order.css', './orders-page.component.css' ]
} )
export class OrdersPageComponent implements OnInit {

  protected store = inject( OrdersStore ) ;
  private router = inject( Router ) ;
  private route = inject( ActivatedRoute ) ;

  private details = viewChild<ElementRef<HTMLElement>>( 'details' ) ;

  protected readonly costOfItem = costOfItem ;
  protected readonly moneyText = moneyText ;
  protected readonly packText = packText ;
  protected readonly stateLabels = STATE_LABELS ;

  // The one to cancel, while that is asked
  protected cancelling = signal<Order | null>( null ) ;

  constructor() {
    this.route.queryParamMap.pipe( takeUntilDestroyed() ).subscribe( params => {
      this.store.chosenId.set( Number( params.get( 'order' ) ) || null ) ;
    } ) ;
  }

  ngOnInit() {
    this.store.load() ;
  }

  protected back() {
    this.router.navigate( [ '/order' ] ) ;
  }

  /** The address has it too, so that coming back shows the same order. */
  protected async select( order:Order ) {
    await this.router.navigate( [], {
      relativeTo: this.route,
      queryParams: { order: order.id },
      replaceUrl: true,
    } ) ;
    if( matchMedia( ONE_PANE ).matches ) {
      this.details()?.nativeElement.scrollIntoView( { behavior: 'smooth' } ) ;
    }
  }

  /** The order is closed there, once what came was checked. */
  protected receive( order:Order ) {
    this.router.navigate( [ '/count' ], { queryParams: { order: order.id } } ) ;
  }

  protected cancel( order:Order ) {
    this.cancelling.set( null ) ;
    this.store.cancel( order.id ) ;
  }
}
