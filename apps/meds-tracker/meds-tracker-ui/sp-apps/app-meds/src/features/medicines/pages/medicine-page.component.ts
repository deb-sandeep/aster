import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { ActivatedRoute, Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { EntryDialogComponent } from '../../../shared/components/entry-dialog.component' ;
import { MedicineDialogComponent } from '../../../shared/components/medicine-dialog.component' ;
import { ColumnHeadComponent } from '../../../shared/components/column-head.component' ;
import { daysOf, doseText } from '../../../shared/entities/dose' ;
import { amountText, packText, stockText } from '../../../shared/entities/form' ;
import { MedicineDetail, StockEntry } from '../../../shared/entities/meds' ;
import { moneyText } from '../../../shared/entities/money' ;
import { strengthText } from '../../../shared/entities/strength' ;
import { labelOf, MedicineStore } from '../state/medicine.store' ;

@Component( {
  selector: 'medicine-page',
  imports: [ AlertsDisplayComponent, ColumnHeadComponent, ConfirmDialogComponent, DatePipe, EntryDialogComponent,
             MedicineDialogComponent, PageTitleComponent, PageToolbarComponent, RouterLink,
             ToolbarActionComponent ],
  templateUrl: './medicine-page.component.html',
  styleUrl: './medicines.css'
} )
export class MedicinePageComponent implements OnInit {

  protected store = inject( MedicineStore ) ;
  private router = inject( Router ) ;
  private id = Number( inject( ActivatedRoute ).snapshot.paramMap.get( 'id' ) ) ;

  protected isChanging = signal( false ) ;
  protected isAddingEntry = signal( false ) ;
  protected isDeleting = signal( false ) ;
  protected deletingEntry = signal<StockEntry | null>( null ) ;

  protected readonly labelOf = labelOf ;
  protected readonly amountText = amountText ;
  protected readonly moneyText = moneyText ;
  protected readonly packText = packText ;
  protected readonly stockText = stockText ;
  protected readonly strengthText = strengthText ;
  protected readonly doseText = doseText ;
  protected readonly daysOf = daysOf ;

  ngOnInit() {
    this.store.load( this.id ) ;
  }

  protected back() {
    this.router.navigate( [ '/medicines' ] ) ;
  }

  protected show( detail:MedicineDetail ) {
    this.isChanging.set( false ) ;
    this.isAddingEntry.set( false ) ;
    this.store.detail.set( detail ) ;
  }

  protected deleteEntry( entry:StockEntry ) {
    this.deletingEntry.set( null ) ;
    this.store.deleteEntry( entry ) ;
  }

  protected async delete() {
    this.isDeleting.set( false ) ;
    if( await this.store.delete() ) {
      this.back() ;
    }
  }
}
