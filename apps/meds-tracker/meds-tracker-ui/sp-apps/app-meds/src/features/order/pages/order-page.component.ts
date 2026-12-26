import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { ActivatedRoute, Router } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { ColumnHeadComponent } from '../../../shared/components/column-head.component' ;
import { today } from '../../../shared/entities/day' ;
import { packText } from '../../../shared/entities/form' ;
import { moneyText } from '../../../shared/entities/money' ;
import { OrderStore } from '../state/order.store' ;
import { STATE_LABELS } from '../state/plan.store' ;

/** An order that was placed: what came, or later what it was. */
@Component( {
  selector: 'order-page',
  imports: [ AlertsDisplayComponent, ColumnHeadComponent, ConfirmDialogComponent, DatePipe, PageTitleComponent,
             PageToolbarComponent, ToolbarActionComponent ],
  templateUrl: './order-page.component.html',
  styleUrl: './order.css'
} )
export class OrderPageComponent implements OnInit {

  protected store = inject( OrderStore ) ;
  private router = inject( Router ) ;
  private id = Number( inject( ActivatedRoute ).snapshot.paramMap.get( 'id' ) ) ;

  protected readonly today = today() ;
  protected readonly moneyText = moneyText ;
  protected readonly packText = packText ;
  protected readonly stateLabels = STATE_LABELS ;

  protected day = signal( today() ) ;
  protected isCancelling = signal( false ) ;

  ngOnInit() {
    this.store.load( this.id ) ;
  }

  protected back() {
    this.router.navigate( [ '/order' ] ) ;
  }

  protected async receive() {
    if( await this.store.receive( this.day() ) ) {
      this.router.navigate( [ '/overview' ] ) ;
    }
  }

  protected cancel() {
    this.isCancelling.set( false ) ;
    this.store.cancel() ;
  }

  protected textOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
