import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;
import { Chemical, Day, EntryKind, Medicine, MedicineDetail, MedicineInput, MonthlyNeed, Order,
         OrderKind, Overview, Person, Plan, RegimenInput, Schedule } from '../entities/meds' ;

@Injectable( {
  providedIn: 'root'
} )
export class MedsApiService extends RemoteService {

  getOverview():Promise<Overview> {
    return this.getPromise( '/Overview' ) ;
  }

  getMonthlyNeeds():Promise<MonthlyNeed[]> {
    return this.getPromise( '/Need' ) ;
  }

  // ---------------- Medicines ----------------

  getMedicines():Promise<Medicine[]> {
    return this.getPromise( '/Medicine' ) ;
  }

  getMedicine( id:number ):Promise<MedicineDetail> {
    return this.getPromise( `/Medicine/${id}` ) ;
  }

  /** @param stock What is there today. Null if it wasn't counted */
  addMedicine( medicine:MedicineInput, stock:number | null ):Promise<MedicineDetail> {
    return this.postPromise( '/Medicine', { medicine, stock } ) ;
  }

  changeMedicine( id:number, medicine:MedicineInput ):Promise<MedicineDetail> {
    return this.putPromise( `/Medicine/${id}`, medicine ) ;
  }

  deleteMedicine( id:number ):Promise<boolean> {
    return this.deletePromise( `/Medicine/${id}` ) ;
  }

  /** @param amount Only a correction can be below 0 */
  addEntry( id:number, day:Day, kind:EntryKind, amount:number,
            note:string | null ):Promise<MedicineDetail> {
    return this.postPromise( `/Medicine/${id}/Stock`, { day, kind, amount, note } ) ;
  }

  deleteEntry( id:number, entryId:number ):Promise<MedicineDetail> {
    return this.deletePromise( `/Medicine/${id}/Stock/${entryId}` ) ;
  }

  /** @param amounts What is there, by medicine */
  count( day:Day, amounts:Record<number, number> ):Promise<Medicine[]> {
    return this.postPromise( '/Medicine/Count', { day, amounts } ) ;
  }

  /** @param amounts What is added to the stock, by medicine */
  addStock( day:Day, amounts:Record<number, number> ):Promise<Medicine[]> {
    return this.postPromise( '/Medicine/Add', { day, amounts } ) ;
  }

  getChemical( id:number ):Promise<Chemical> {
    return this.getPromise( `/Chemical/${id}` ) ;
  }

  // ---------------- People ----------------

  getPeople():Promise<Person[]> {
    return this.getPromise( '/Person' ) ;
  }

  getPerson( id:number ):Promise<Person> {
    return this.getPromise( `/Person/${id}` ) ;
  }

  addPerson( name:string ):Promise<Person> {
    return this.postPromise( '/Person', { name } ) ;
  }

  renamePerson( id:number, name:string ):Promise<Person> {
    return this.putPromise( `/Person/${id}`, { name } ) ;
  }

  removePerson( id:number ):Promise<boolean> {
    return this.deletePromise( `/Person/${id}` ) ;
  }

  startRegimen( personId:number, regimen:RegimenInput ):Promise<Person> {
    return this.postPromise( `/Person/${personId}/Regimen`, regimen ) ;
  }

  correctRegimen( id:number, regimen:RegimenInput ):Promise<Person> {
    return this.putPromise( `/Person/Regimen/${id}`, regimen ) ;
  }

  changeDose( id:number, regimen:RegimenInput ):Promise<Person> {
    return this.postPromise( `/Person/Regimen/${id}/ChangeDose`, regimen ) ;
  }

  stopRegimen( id:number, day:Day ):Promise<Person> {
    return this.postPromise( `/Person/Regimen/${id}/Stop`, { day } ) ;
  }

  deleteRegimen( id:number ):Promise<boolean> {
    return this.deletePromise( `/Person/Regimen/${id}` ) ;
  }

  // ---------------- Orders ----------------

  getPlan( kind:OrderKind ):Promise<Plan> {
    return this.getPromise( `/Order/Plan/${kind}` ) ;
  }

  changePacks( kind:OrderKind, medicineId:number, packs:number ):Promise<Plan> {
    return this.putPromise( `/Order/Plan/${kind}/${medicineId}`, { packs } ) ;
  }

  /** With the usual discount or without any. */
  changeDiscount( kind:OrderKind, isDiscounted:boolean ):Promise<Plan> {
    return this.putPromise( `/Order/Plan/${kind}/Discount`, { discounted: isDiscounted } ) ;
  }

  /** @param packs By medicine, as the page shows them */
  place( kind:OrderKind, orderDate:Day, packs:Record<number, number> ):Promise<Order> {
    return this.postPromise( `/Order/Plan/${kind}/Place`, { orderDate, packs } ) ;
  }

  /** The last one that was placed first. */
  getOrders():Promise<Order[]> {
    return this.getPromise( '/Order' ) ;
  }

  getOrder( id:number ):Promise<Order> {
    return this.getPromise( `/Order/${id}` ) ;
  }

  receive( id:number, day:Day, packs:Record<number, number> ):Promise<Order> {
    return this.postPromise( `/Order/${id}/Receive`, { day, packs } ) ;
  }

  cancelOrder( id:number ):Promise<Order> {
    return this.postPromise( `/Order/${id}/Cancel` ) ;
  }

  getSettings():Promise<Schedule> {
    return this.getPromise( '/Order/Settings' ) ;
  }

  changeSettings( schedule:Schedule ):Promise<Schedule> {
    return this.putPromise( '/Order/Settings', schedule ) ;
  }
}
