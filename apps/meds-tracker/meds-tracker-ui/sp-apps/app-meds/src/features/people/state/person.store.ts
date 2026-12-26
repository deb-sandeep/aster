import { computed, Injectable, signal } from '@angular/core' ;
import { daysOf, doseText, perDay, periodText } from '../../../shared/entities/dose' ;
import { Day, Medicine, Person, Regimen } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { Column, TableView } from '../../../shared/state/table-view' ;

const COLUMNS:Record<string, Column<Regimen>> = {
  medicine: {
    value: r => r.medicineName,
    text: r => `${r.medicineName} ${r.note ?? ''}`,
  },
  dose: {
    value: r => perDay( r ),
    text: r => doseText( r ),
  },
  days: { value: r => daysOf( r ) },
  period: {
    value: r => r.startDate,
    text: r => periodText( r ),
  },
} ;

@Injectable()
export class PersonStore extends BaseStore {

  readonly person = signal<Person | null>( null ) ;
  readonly medicines = signal<Medicine[]>( [] ) ;

  readonly current = computed( () => this.person()?.regimens.filter( r => r.current ) ?? [] ) ;
  readonly ended = computed( () => this.person()?.regimens.filter( r => !r.current ) ?? [] ) ;

  readonly currentTable = new TableView<Regimen>( () => this.current(), r => r.id, COLUMNS ) ;
  readonly endedTable = new TableView<Regimen>( () => this.ended(), r => r.id, COLUMNS ) ;

  load( id:number ):Promise<boolean> {
    return this.attempt( async () => {
      const [ person, medicines ] = await Promise.all( [ this.api.getPerson( id ),
                                                         this.api.getMedicines() ] ) ;
      this.person.set( person ) ;
      this.medicines.set( medicines ) ;
    } ) ;
  }

  rename( name:string ):Promise<boolean> {
    return this.attempt(
      async () => this.person.set( await this.api.renamePerson( this.person()!.id, name ) ) ) ;
  }

  remove():Promise<boolean> {
    return this.attempt( async () => { await this.api.removePerson( this.person()!.id ) ; } ) ;
  }

  /** @return Whether anything of it is left over once nobody takes it any more */
  async stop( regimen:Regimen, day:Day ):Promise<boolean> {
    let isLeftOver = false ;
    await this.attempt( async () => {
      this.person.set( await this.api.stopRegimen( regimen.id, day ) ) ;
      const medicine = ( await this.api.getMedicine( regimen.medicineId ) ).medicine ;
      isLeftOver = !medicine.inUse && medicine.left > 0 ;
    } ) ;
    return isLeftOver ;
  }

  async deleteRegimen( regimen:Regimen ):Promise<void> {
    await this.attempt( async () => { await this.api.deleteRegimen( regimen.id ) ; } ) ;
    await this.load( this.person()!.id ) ;
  }
}
