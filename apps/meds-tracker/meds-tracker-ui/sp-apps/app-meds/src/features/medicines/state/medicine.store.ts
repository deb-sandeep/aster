import { computed, Injectable, signal } from '@angular/core' ;
import { ENTRY_KINDS } from '../../../shared/components/entry-dialog.component' ;
import { dayText } from '../../../shared/entities/day' ;
import { daysOf, doseText, perDay, periodText } from '../../../shared/entities/dose' ;
import { amountText } from '../../../shared/entities/form' ;
import { EntryKind, MedicineDetail, Regimen, StockEntry } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { TableView } from '../../../shared/state/table-view' ;

export function labelOf( kind:EntryKind ):string {
  return ENTRY_KINDS.find( k => k.id === kind )!.label ;
}

@Injectable()
export class MedicineStore extends BaseStore {

  readonly detail = signal<MedicineDetail | null>( null ) ;

  private regimens = computed( () => this.detail()?.regimens ?? [] ) ;
  private entries = computed( () => this.detail()?.entries ?? [] ) ;

  readonly regimensTable = new TableView<Regimen>( () => this.regimens(), r => r.id, {
    person: { value: r => r.personName },
    dose: {
      value: r => perDay( r ),
      text: r => doseText( r ),
    },
    days: { value: r => daysOf( r ) },
    period: {
      value: r => r.startDate,
      text: r => periodText( r ),
    },
  } ) ;

  readonly entriesTable = new TableView<StockEntry>( () => this.entries(), e => e.id, {
    day: {
      value: e => e.day,
      text: e => dayText( e.day ),
    },
    kind: { value: e => labelOf( e.kind ) + ( e.fromOrder ? ', from an order' : '' ) },
    amount: {
      value: e => e.amount,
      text: e => amountText( e.amount, this.detail()!.medicine.form ),
    },
    note: { value: e => e.note },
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
