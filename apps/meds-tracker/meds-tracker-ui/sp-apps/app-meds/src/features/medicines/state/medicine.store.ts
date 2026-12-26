import { Injectable, signal } from '@angular/core' ;
import { MedicineDetail, StockEntry } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;

@Injectable()
export class MedicineStore extends BaseStore {

  readonly detail = signal<MedicineDetail | null>( null ) ;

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
