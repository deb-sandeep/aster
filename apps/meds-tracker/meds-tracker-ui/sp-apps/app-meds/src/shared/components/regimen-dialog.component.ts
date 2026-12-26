import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core' ;
import { ModalDialogComponent } from '@aster/client-core' ;
import { MedsApiService } from '../api/meds-api.service' ;
import { today } from '../entities/day' ;
import { WEEKDAYS, weekdayName } from '../entities/dose' ;
import { infoOf } from '../entities/form' ;
import { DayPattern, Medicine, Person, Regimen, RegimenInput } from '../entities/meds' ;

/** CHANGE keeps the past as it was, and CORRECT rewrites it. */
export type RegimenMode = 'START' | 'CHANGE' | 'CORRECT' ;

const TIMES = [
  { id: 'morning', label: 'Morning' },
  { id: 'afternoon', label: 'Afternoon' },
  { id: 'evening', label: 'Evening' },
  { id: 'night', label: 'Night' },
] as const ;

type Time = typeof TIMES[ number ][ 'id' ] ;

const TITLES:Record<RegimenMode, string> = {
  START: 'Add medicine',
  CHANGE: 'Change dose',
  CORRECT: 'Correct a mistake',
} ;

/** Who takes how much, and when. Create it only while it is open. */
@Component( {
  selector: 'regimen-dialog',
  imports: [ ModalDialogComponent ],
  templateUrl: './regimen-dialog.component.html',
  styleUrl: './dialog.css'
} )
export class RegimenDialogComponent implements OnInit {

  private api = inject( MedsApiService ) ;

  personId = input.required<number>() ;
  medicines = input.required<Medicine[]>() ;
  mode = input<RegimenMode>( 'START' ) ;
  // Null to add one
  regimen = input<Regimen | null>( null ) ;
  // The medicine that is chosen at first
  medicineId = input<number | null>( null ) ;

  closed = output<void>() ;
  saved = output<Person>() ;
  newMedicine = output<void>() ;

  protected readonly times = TIMES ;
  protected readonly weekdays = WEEKDAYS ;
  protected readonly weekdayName = weekdayName ;

  protected messages = signal<string[]>( [] ) ;
  protected draft = signal<RegimenInput>( {
    medicineId: 0,
    morning: 0,
    afternoon: 0,
    evening: 0,
    night: 0,
    dayPattern: 'DAILY',
    weekdays: [],
    intervalDays: null,
    monthDay: null,
    startDate: today(),
    endDate: null,
    note: null,
  } ) ;

  protected title = computed( () => TITLES[ this.mode() ] ) ;
  protected form = computed( () => {
    const medicine = this.medicines().find( m => m.id === this.draft().medicineId ) ;
    return infoOf( medicine?.form ?? this.regimen()?.form ?? 'TABLET' ) ;
  } ) ;

  ngOnInit() {
    const r = this.regimen() ;
    if( r ) {
      this.draft.set( {
        medicineId: r.medicineId,
        morning: r.morning,
        afternoon: r.afternoon,
        evening: r.evening,
        night: r.night,
        dayPattern: r.dayPattern,
        weekdays: r.weekdays,
        intervalDays: r.intervalDays,
        monthDay: r.monthDay,
        startDate: this.mode() === 'CHANGE' && r.startDate < today() ? today() : r.startDate,
        endDate: r.endDate,
        note: r.note,
      } ) ;
    }
    else this.change( { medicineId: this.medicineId() ?? 0 } ) ;
  }

  protected change( values:Partial<RegimenInput> ) {
    this.draft.update( d => ( { ...d, ...values } ) ) ;
  }

  protected setDose( time:Time, event:Event ) {
    this.change( { [ time ]: +this.textOf( event ) } ) ;
  }

  protected setPattern( event:Event ) {
    this.change( { dayPattern: this.textOf( event ) as DayPattern } ) ;
  }

  protected toggleWeekday( day:string ) {
    const days = this.draft().weekdays ;
    this.change( { weekdays: days.includes( day ) ? days.filter( d => d !== day ) : [ ...days, day ] } ) ;
  }

  protected textOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }

  protected async save() {
    const draft = this.draft() ;
    const error = !draft.medicineId ? 'Choose a medicine' : !draft.startDate ? 'Enter the first day' : null ;
    if( error ) {
      this.messages.set( [ `ERROR: ${error}` ] ) ;
      return ;
    }
    try {
      this.saved.emit( await this.send( draft ) ) ;
    }
    catch( e ) {
      this.messages.set( [ `ERROR: ${e}` ] ) ;
    }
  }

  private send( draft:RegimenInput ):Promise<Person> {
    const r = this.regimen() ;
    if( !r ) return this.api.startRegimen( this.personId(), draft ) ;
    return this.mode() === 'CHANGE' ? this.api.changeDose( r.id, draft )
                                    : this.api.correctRegimen( r.id, draft ) ;
  }
}
