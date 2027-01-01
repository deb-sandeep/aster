import { computed, Injectable, signal } from '@angular/core' ;
import { choiceColumn, numberColumn, TableView, textColumn } from '@aster/client-core' ;
import { ENTRY_KINDS } from '../../../shared/components/entry-dialog.component' ;
import { daysOf, doseText, perDay, periodText } from '../../../shared/entities/dose' ;
import { EntryKind, MedicineDetail, Regimen, StockEntry } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { dayColumn } from '../../../shared/state/day-column' ;

export function labelOf( kind:EntryKind ):string {
  return ENTRY_KINDS.find( k => k.id === kind )!.label ;
}

@Injectable()
export class MedicineStore extends BaseStore {

  readonly detail = signal<MedicineDetail | null>( null ) ;

  private regimens = computed( () => this.detail()?.regimens ?? [] ) ;
  private entries = computed( () => this.detail()?.entries ?? [] ) ;

  readonly regimensTable = new TableView<Regimen>( () => this.regimens(), {
    person: choiceColumn( r => r.personName ),
    dose: textColumn( perDay, doseText ),
    days: choiceColumn( daysOf ),
    period: textColumn( r => r.startDate, periodText ),
  } ) ;

  readonly entriesTable = new TableView<StockEntry>( () => this.entries(), {
    day: dayColumn( e => e.day ),
    kind: choiceColumn( e => labelOf( e.kind ) + ( e.fromOrder ? ', from an order' : '' ) ),
    amount: numberColumn( e => e.amount ),
    note: textColumn( e => e.note ),
  } ) ;

  load( id:number ):Promise<boolean> {
    return this.attempt( async () => this.detail.set( await this.api.getMedicine( id ) ) ) ;
  }

  deleteEntry( entry:StockEntry ):Promise<boolean> {
    return this.attempt( async () => this.detail.set(
      await this.api.deleteEntry( this.detail()!.medicine.id, entry.id ) ) ) ;
  }

  delete():Promise<boolean> {
    return this.attempt( async () => { await this.api.deleteMedicine( this.detail()!.medicine.id ) ; } ) ;
  }
}
