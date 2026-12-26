import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { EntryDialogComponent } from '../../../shared/components/entry-dialog.component' ;
import { MedicineDialogComponent } from '../../../shared/components/medicine-dialog.component' ;
import { amountText, packName, packText, stockText } from '../../../shared/entities/form' ;
import { EntryKind, Medicine, MedicineDetail } from '../../../shared/entities/meds' ;
import { moneyText } from '../../../shared/entities/money' ;
import { MedicinesStore } from '../state/medicines.store' ;

interface Removal {
  medicine:Medicine ;
  kind:EntryKind ;
  amount:number ;
}

@Component( {
  selector: 'medicines-page',
  imports: [ AlertsDisplayComponent, ConfirmDialogComponent, DatePipe, EntryDialogComponent,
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

  protected readonly moneyText = moneyText ;
  protected readonly packText = packText ;
  protected readonly stockText = stockText ;

  ngOnInit() {
    this.store.load() ;
  }

  protected fullPacks( m:Medicine ):number {
    return Math.floor( m.left / m.packSize ) ;
  }

  protected fullText( m:Medicine ):string {
    return `${this.fullPacks( m )} ${packName( m.packType, this.fullPacks( m ) )}` ;
  }

  protected openText( m:Medicine ):string {
    return amountText( m.left % m.packSize, m.form ) ;
  }

  // A pharmacy takes back only full packs
  protected return( medicine:Medicine ) {
    this.removal.set( {
      medicine,
      kind: 'RETURNED',
      amount: this.fullPacks( medicine ) * medicine.packSize,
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
