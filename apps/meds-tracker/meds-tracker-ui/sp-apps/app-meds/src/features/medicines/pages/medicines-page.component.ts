import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { EntryDialogComponent } from '../../../shared/components/entry-dialog.component' ;
import { MedicineDialogComponent } from '../../../shared/components/medicine-dialog.component' ;
import { ColumnHeadComponent } from '../../../shared/components/column-head.component' ;
import { packText, stockText } from '../../../shared/entities/form' ;
import { EntryKind, Medicine, MedicineDetail } from '../../../shared/entities/meds' ;
import { moneyText } from '../../../shared/entities/money' ;
import { fullPacks, fullText, MedicinesStore, openText } from '../state/medicines.store' ;

interface Removal {
  medicine:Medicine ;
  kind:EntryKind ;
  amount:number ;
}

@Component( {
  selector: 'medicines-page',
  imports: [ AlertsDisplayComponent, ColumnHeadComponent, ConfirmDialogComponent, DatePipe, EntryDialogComponent,
             MedicineDialogComponent, PageTitleComponent, PageToolbarComponent, RouterLink,
             ToolbarActionComponent ],
  templateUrl: './medicines-page.component.html',
  styleUrl: './medicines.css'
} )
export class MedicinesPageComponent implements OnInit {

  protected store = inject( MedicinesStore ) ;
  private router = inject( Router ) ;

  protected isAdding = signal( false ) ;
  protected removal = signal<Removal | null>( null ) ;
  protected deleting = signal<Medicine | null>( null ) ;

  protected readonly fullText = fullText ;
  protected readonly openText = openText ;
  protected readonly moneyText = moneyText ;
  protected readonly packText = packText ;
  protected readonly stockText = stockText ;

  ngOnInit() {
    this.store.load() ;
  }

  // A pharmacy takes back only full packs
  protected return( medicine:Medicine ) {
    this.removal.set( {
      medicine,
      kind: 'RETURNED',
      amount: fullPacks( medicine ) * medicine.packSize,
    } ) ;
  }

  protected throwAway( medicine:Medicine ) {
    this.removal.set( {
      medicine,
      kind: 'DISCARDED',
      amount: medicine.left,
    } ) ;
  }

  protected removed() {
    this.removal.set( null ) ;
    this.store.load() ;
  }

  protected added( detail:MedicineDetail ) {
    this.router.navigate( [ '/medicines', detail.medicine.id ] ) ;
  }

  protected delete( medicine:Medicine ) {
    this.deleting.set( null ) ;
    this.store.delete( medicine ) ;
  }

  protected textOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
