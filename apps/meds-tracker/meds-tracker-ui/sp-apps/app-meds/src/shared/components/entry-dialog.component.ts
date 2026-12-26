import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core' ;
import { ModalDialogComponent } from '@aster/client-core' ;
import { MedsApiService } from '../api/meds-api.service' ;
import { today } from '../entities/day' ;
import { infoOf } from '../entities/form' ;
import { EntryKind, Medicine, MedicineDetail } from '../entities/meds' ;

export const ENTRY_KINDS:{ id:EntryKind ; label:string ; amount:string }[] = [
  { id: 'COUNT', label: 'Counted', amount: 'What is there' },
  { id: 'RECEIVED', label: 'Received', amount: 'Added' },
  { id: 'RETURNED', label: 'Returned', amount: 'Returned' },
  { id: 'DISCARDED', label: 'Thrown away', amount: 'Thrown away' },
  { id: 'CORRECTION', label: 'Correction', amount: 'Added, or removed with a minus' },
] ;

/** One change of the stock. Create it only while it is open. */
@Component( {
  selector: 'entry-dialog',
  imports: [ ModalDialogComponent ],
  templateUrl: './entry-dialog.component.html',
  styleUrl: './dialog.css'
} )
export class EntryDialogComponent implements OnInit {

  private api = inject( MedsApiService ) ;

  medicine = input.required<Medicine>() ;
  // Chosen at first
  kind = input<EntryKind>( 'COUNT' ) ;
  amount = input<number | null>( null ) ;

  closed = output<void>() ;
  saved = output<MedicineDetail>() ;

  protected readonly kinds = ENTRY_KINDS ;
  protected readonly lastDay = today() ;
  protected messages = signal<string[]>( [] ) ;
  protected chosenKind = signal<EntryKind>( 'COUNT' ) ;
  protected chosenAmount = signal( '' ) ;
  protected day = signal( today() ) ;
  protected note = signal( '' ) ;

  protected units = computed( () => infoOf( this.medicine().form ).units ) ;
  protected amountLabel = computed(
    () => this.kinds.find( k => k.id === this.chosenKind() )!.amount ) ;

  ngOnInit() {
    this.chosenKind.set( this.kind() ) ;
    this.chosenAmount.set( this.amount()?.toString() ?? '' ) ;
  }

  protected setKind( event:Event ) {
    this.chosenKind.set( this.textOf( event ) as EntryKind ) ;
  }

  protected textOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }

  protected async save() {
    if( this.chosenAmount() === '' || !this.day() ) {
      this.messages.set( [ 'ERROR: Enter an amount and a day' ] ) ;
      return ;
    }
    try {
      this.saved.emit( await this.api.addEntry( this.medicine().id, this.day(), this.chosenKind(),
                                                +this.chosenAmount(), this.note() || null ) ) ;
    }
    catch( e ) {
      this.messages.set( [ `ERROR: ${e}` ] ) ;
    }
  }
}
