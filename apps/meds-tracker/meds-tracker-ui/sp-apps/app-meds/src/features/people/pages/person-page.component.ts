import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { ActivatedRoute, Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, ModalDialogComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { MedicineDialogComponent } from '../../../shared/components/medicine-dialog.component' ;
import { RegimenDialogComponent, RegimenMode } from '../../../shared/components/regimen-dialog.component' ;
import { ColumnHeadComponent } from '../../../shared/components/column-head.component' ;
import { today } from '../../../shared/entities/day' ;
import { daysOf, doseText } from '../../../shared/entities/dose' ;
import { MedicineDetail, Person, Regimen } from '../../../shared/entities/meds' ;
import { PersonStore } from '../state/person.store' ;

interface Editing {
  mode:RegimenMode ;
  regimen:Regimen | null ;
}

@Component( {
  selector: 'person-page',
  imports: [ AlertsDisplayComponent, ColumnHeadComponent, ConfirmDialogComponent, DatePipe, MedicineDialogComponent,
             ModalDialogComponent, PageTitleComponent, PageToolbarComponent, RegimenDialogComponent,
             RouterLink, ToolbarActionComponent ],
  templateUrl: './person-page.component.html',
  styleUrl: './people.css'
} )
export class PersonPageComponent implements OnInit {

  protected store = inject( PersonStore ) ;
  private router = inject( Router ) ;
  private id = Number( inject( ActivatedRoute ).snapshot.paramMap.get( 'id' ) ) ;

  protected editing = signal<Editing | null>( null ) ;
  // Takes the place of the other dialog until the medicine is there
  protected isAddingMedicine = signal( false ) ;
  protected newMedicineId = signal<number | null>( null ) ;
  protected stopping = signal<Regimen | null>( null ) ;
  protected lastDay = signal( today() ) ;
  protected leftOver = signal<Regimen | null>( null ) ;
  protected deleting = signal<Regimen | null>( null ) ;
  protected newName = signal<string | null>( null ) ;
  protected isRemoving = signal( false ) ;

  protected readonly doseText = doseText ;
  protected readonly daysOf = daysOf ;

  ngOnInit() {
    this.store.load( this.id ) ;
  }

  protected back() {
    this.router.navigate( [ '/people' ] ) ;
  }

  protected edit( mode:RegimenMode, regimen:Regimen | null = null ) {
    this.newMedicineId.set( null ) ;
    this.editing.set( {
      mode,
      regimen,
    } ) ;
  }

  protected async medicineAdded( detail:MedicineDetail ) {
    await this.store.load( this.id ) ;
    this.newMedicineId.set( detail.medicine.id ) ;
    this.isAddingMedicine.set( false ) ;
  }

  protected saved( person:Person ) {
    this.editing.set( null ) ;
    this.store.person.set( person ) ;
  }

  protected ask( regimen:Regimen ) {
    this.lastDay.set( today() ) ;
    this.leftOver.set( null ) ;
    this.stopping.set( regimen ) ;
  }

  protected async stop( regimen:Regimen ) {
    this.stopping.set( null ) ;
    if( await this.store.stop( regimen, this.lastDay() ) ) {
      this.leftOver.set( regimen ) ;
    }
  }

  protected deleteRegimen( regimen:Regimen ) {
    this.deleting.set( null ) ;
    this.store.deleteRegimen( regimen ) ;
  }

  protected rename() {
    const name = this.newName() ;
    this.newName.set( null ) ;
    if( name?.trim() ) {
      this.store.rename( name ) ;
    }
  }

  protected async remove() {
    this.isRemoving.set( false ) ;
    if( await this.store.remove() ) {
      this.back() ;
    }
  }

  protected textOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
