import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core' ;
import { ModalDialogComponent } from '@aster/client-core' ;
import { MedsApiService } from '../api/meds-api.service' ;
import { amountText, BOTTLE_PARTS, FORMS, infoOf, PACK_TYPES, packName } from '../entities/form' ;
import { Form, MedicineDetail, MedicineInput, PackType } from '../entities/meds' ;

/** Adds a medicine with its stock, or changes one. Its description can only be changed later. Create it only while it is open. */
@Component( {
  selector: 'medicine-dialog',
  imports: [ ModalDialogComponent ],
  templateUrl: './medicine-dialog.component.html',
  styleUrl: './dialog.css'
} )
export class MedicineDialogComponent implements OnInit {

  private api = inject( MedsApiService ) ;

  // Null to add one
  detail = input<MedicineDetail | null>( null ) ;

  closed = output<void>() ;
  saved = output<MedicineDetail>() ;

  protected readonly forms = FORMS ;
  protected readonly packTypes = PACK_TYPES ;
  protected messages = signal<string[]>( [] ) ;
  protected draft = signal<MedicineInput>( {
    name: '',
    form: 'TABLET',
    packType: 'STRIP',
    packSize: 15,
    packPrice: null,
    composition: null,
    purpose: null,
    mechanism: null,
    notes: null,
  } ) ;
  protected info = computed( () => infoOf( this.draft().form ) ) ;

  // As entered. Both empty means that it wasn't counted
  protected fullPacks = signal( '' ) ;
  protected open = signal( '' ) ;
  protected stock = computed( () => this.fullPacks() === '' && this.open() === ''
    ? null : +this.fullPacks() * this.draft().packSize + +this.open() ) ;

  protected readonly amountText = amountText ;
  protected readonly packName = packName ;
  protected readonly parts = BOTTLE_PARTS ;

  ngOnInit() {
    const d = this.detail() ;
    if( d ) {
      this.draft.set( {
        name: d.medicine.name,
        form: d.medicine.form,
        packType: d.medicine.packType,
        packSize: d.medicine.packSize,
        packPrice: d.medicine.packPrice,
        composition: d.composition,
        purpose: d.purpose,
        mechanism: d.mechanism,
        notes: d.notes,
      } ) ;
    }
  }

  protected change( values:Partial<MedicineInput> ) {
    this.draft.update( d => ( { ...d, ...values } ) ) ;
  }

  protected setForm( form:Form ) {
    const info = infoOf( form ) ;
    this.change( {
      form,
      packType: info.usualPack,
      packSize: info.usualSize,
    } ) ;
    // It was in the other unit
    this.open.set( '' ) ;
  }

  protected setPackType( event:Event ) {
    this.change( { packType: this.textOf( event ) as PackType } ) ;
  }

  protected setPrice( event:Event ) {
    const text = this.textOf( event ) ;
    this.change( { packPrice: text === '' ? null : +text } ) ;
  }

  protected labelOf( type:PackType ):string {
    const name = packName( type, 1 ) ;
    return name.charAt( 0 ).toUpperCase() + name.slice( 1 ) ;
  }

  protected textOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }

  protected async save() {
    const error = !this.draft().name.trim() ? 'Enter a name'
      : !Number.isInteger( +this.fullPacks() ) || +this.fullPacks() < 0 || +this.open() < 0
        ? 'Full packs must be a whole number, and nothing can be below 0' : null ;
    if( error ) {
      this.messages.set( [ `ERROR: ${error}` ] ) ;
      return ;
    }
    try {
      const d = this.detail() ;
      this.saved.emit( d ? await this.api.changeMedicine( d.medicine.id, this.draft() )
                         : await this.api.addMedicine( this.draft(), this.stock() ) ) ;
    }
    catch( e ) {
      this.messages.set( [ `ERROR: ${e}` ] ) ;
    }
  }
}
